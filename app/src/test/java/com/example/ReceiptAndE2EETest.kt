package com.example

import com.example.core.ChatActivityResolver
import com.example.core.E2EECryptoManager
import com.example.core.MessageReceiptState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptAndE2EETest {

    private val alice = "uid_alice"
    private val bob = "uid_bob"
    private val charlie = "uid_charlie"

    @Before
    fun setup() {
        E2EECryptoManager.clearInMemoryForTesting()
    }

    @After
    fun teardown() {
        E2EECryptoManager.clearInMemoryForTesting()
    }

    @Test
    fun `receiptState transitions from SENT to DELIVERED to READ for DM and Group`() {
        val dmMembers = listOf(alice, bob)

        // Recipient offline / data off -> only sender in delivered/read -> SENT (1 brown tick)
        assertEquals(
            MessageReceiptState.SENT,
            ChatActivityResolver.resolveReceiptState(
                memberUids = dmMembers,
                senderId = alice,
                currentUserId = alice,
                deliveredToUids = listOf(alice),
                readByUids = listOf(alice)
            )
        )

        // Recipient online, message delivered -> DELIVERED (2 brown ticks)
        assertEquals(
            MessageReceiptState.DELIVERED,
            ChatActivityResolver.resolveReceiptState(
                memberUids = dmMembers,
                senderId = alice,
                currentUserId = alice,
                deliveredToUids = listOf(alice, bob),
                readByUids = listOf(alice)
            )
        )

        // Recipient opened conversation with readReceipts enabled -> READ (2 blue ticks)
        assertEquals(
            MessageReceiptState.READ,
            ChatActivityResolver.resolveReceiptState(
                memberUids = dmMembers,
                senderId = alice,
                currentUserId = alice,
                deliveredToUids = listOf(alice, bob),
                readByUids = listOf(alice, bob)
            )
        )

        // Group: Charlie delivers, neither has read -> DELIVERED; Charlie reads -> READ
        val groupMembers = listOf(alice, bob, charlie)
        assertEquals(
            MessageReceiptState.DELIVERED,
            ChatActivityResolver.resolveReceiptState(
                memberUids = groupMembers,
                senderId = alice,
                currentUserId = alice,
                deliveredToUids = listOf(alice, charlie),
                readByUids = listOf(alice)
            )
        )
        assertEquals(
            MessageReceiptState.READ,
            ChatActivityResolver.resolveReceiptState(
                memberUids = groupMembers,
                senderId = alice,
                currentUserId = alice,
                deliveredToUids = listOf(alice, charlie),
                readByUids = listOf(alice, charlie)
            )
        )
    }

    @Test
    fun `e2ee v2 message and preview roundtrip succeeds for both sender and recipient`() {
        val alicePub = E2EECryptoManager.ensureIdentityKeyPair(alice)
        val bobPub = E2EECryptoManager.ensureIdentityKeyPair(bob)
        assertNotNull(alicePub)
        assertNotNull(bobPub)

        val keysMap = mapOf(
            alice to listOf(alicePub!!),
            bob to listOf(bobPub!!)
        )
        val chatId = "dm_alice_bob"
        val msgId = "msg_test_1"
        val plaintext = "Hello, how are you?"

        val env = E2EECryptoManager.encryptEnvelopeV2(
            senderUid = alice,
            chatId = chatId,
            messageId = msgId,
            recipientPublicKeysByUid = keysMap,
            text = plaintext,
            mediaBase64 = "JVBERi0xLjQ=",
            attachmentName = "Contract.pdf",
            attachmentMimeType = "application/pdf"
        )
        assertNotNull(env)

        // Both Alice (sender) and Bob (recipient) decrypt cleanly
        val bobDecrypted = E2EECryptoManager.decryptEnvelopeV2(
            myUid = bob,
            chatId = chatId,
            messageId = msgId,
            senderId = alice,
            ciphertextBase64 = env!!.ciphertextBase64,
            ivBase64 = env.ivBase64,
            wrappedKeys = env.wrappedKeys,
            mediaCiphertextBase64 = env.mediaCiphertextBase64,
            mediaIvBase64 = env.mediaIvBase64
        )
        assertTrue(bobDecrypted is E2EECryptoManager.DecryptionOutcome.Success)
        val bobSuccess = bobDecrypted as E2EECryptoManager.DecryptionOutcome.Success
        assertEquals(plaintext, bobSuccess.text)
        assertEquals("JVBERi0xLjQ=", bobSuccess.mediaBase64)
        assertEquals("Contract.pdf", bobSuccess.attachmentName)

        // Encrypted chat preview roundtrip
        val previewEnv = E2EECryptoManager.encryptPreviewV2(
            senderUid = alice,
            chatId = chatId,
            messageId = msgId,
            recipientPublicKeysByUid = keysMap,
            messageType = "TEXT",
            text = plaintext
        )
        assertNotNull(previewEnv)
        val previewDecrypted = E2EECryptoManager.decryptPreviewV2(
            myUid = bob,
            chatId = chatId,
            messageId = msgId,
            senderId = alice,
            ciphertextBase64 = previewEnv!!.ciphertextBase64,
            ivBase64 = previewEnv.ivBase64,
            wrappedKeys = previewEnv.wrappedKeys
        )
        assertTrue(previewDecrypted is E2EECryptoManager.DecryptionOutcome.Success)
        assertEquals(plaintext, (previewDecrypted as E2EECryptoManager.DecryptionOutcome.Success).text)

        // Encrypted key backup export + restore to fresh memory ring
        val backup = E2EECryptoManager.exportEncryptedKeyBackup(bob, "strong-pass-123")
        assertNotNull(backup)
        E2EECryptoManager.clearInMemoryForTesting(bob)
        val restored = kotlinx.coroutines.runBlocking {
            E2EECryptoManager.importEncryptedKeyBackup(
                uid = bob,
                passphrase = "strong-pass-123",
                encryptedBlobBase64 = backup!!.encryptedBlobBase64,
                saltBase64 = backup.saltBase64,
                ivBase64 = backup.ivBase64,
                prefs = null
            )
        }
        assertTrue(restored.isSuccess)
        assertEquals(1, restored.getOrNull())

        val decryptedAfterRestore = E2EECryptoManager.decryptEnvelopeV2(
            myUid = bob,
            chatId = chatId,
            messageId = msgId,
            senderId = alice,
            ciphertextBase64 = env.ciphertextBase64,
            ivBase64 = env.ivBase64,
            wrappedKeys = env.wrappedKeys
        )
        assertTrue(decryptedAfterRestore is E2EECryptoManager.DecryptionOutcome.Success)
        assertEquals(plaintext, (decryptedAfterRestore as E2EECryptoManager.DecryptionOutcome.Success).text)
    }
}
