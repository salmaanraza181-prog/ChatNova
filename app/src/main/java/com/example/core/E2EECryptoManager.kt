package com.example.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.flow.firstOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Audited standard JCA End-to-End Encryption manager implementing:
 * - EC P-256 (secp256r1) device identity key pairs sealed at rest via AndroidKeyStore AES-256-GCM
 *   (API 23+ compatible across minSdk=24..36, with JVM fallback for Robolectric unit tests)
 * - Ephemeral ECDH + RFC 5869 HKDF-SHA256 + AES-256-GCM authenticated envelope encryption (v2)
 *   supporting 1:1, Group, multi-device recipients, encrypted media, encrypted reply previews,
 *   and encrypted chat list previews
 * - PBKDF2WithHmacSHA256 (120k iterations) + AES-256-GCM encrypted key backup/recovery
 * - Full backward compatibility for v1 ECDH messages when historical keys remain on device
 */
object E2EECryptoManager {
    private const val TAG = "E2EECrypto"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val LEGACY_ECDH_ALIAS_PREFIX = "chatnova_ecdh_"
    private const val MASTER_WRAP_ALIAS_PREFIX = "chatnova_master_wrap_"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128
    private const val CEK_BYTES = 32
    private const val PBKDF2_ITERATIONS = 120_000
    const val PROTOCOL_VERSION_V2 = 2

    data class IdentityKeyInfo(
        val keyId: String,
        val publicKeyBase64: String
    )

    data class StoredKeyRecord(
        val keyId: String,
        val publicKeyBase64: String,
        val wrappedPrivateKeyBase64: String,
        val wrapIvBase64: String,
        val createdAtMs: Long,
        val isPrimary: Boolean,
        val keyStoreProtected: Boolean
    )

    data class EncryptedEnvelopeV2(
        val encryptionVersion: Int = PROTOCOL_VERSION_V2,
        val senderKeyId: String,
        val senderPublicKeyBase64: String,
        val ciphertextBase64: String,
        val ivBase64: String,
        val wrappedKeys: Map<String, String>,
        val mediaCiphertextBase64: String? = null,
        val mediaIvBase64: String? = null
    )

    data class EncryptedPreviewV2(
        val encryptionVersion: Int = PROTOCOL_VERSION_V2,
        val senderKeyId: String,
        val ciphertextBase64: String,
        val ivBase64: String,
        val wrappedKeys: Map<String, String>
    )

    enum class DecryptionErrorReason {
        KEY_NOT_ON_DEVICE,
        KEY_SYNC_REQUIRED,
        PEER_KEY_MISSING,
        INTEGRITY_FAILED
    }

    sealed interface DecryptionOutcome {
        data class Success(
            val text: String,
            val replyToPreview: String? = null,
            val mediaBase64: String? = null,
            val attachmentName: String? = null,
            val attachmentMimeType: String? = null,
            val messageTypeHint: String? = null
        ) : DecryptionOutcome

        data class Error(
            val reason: DecryptionErrorReason,
            val message: String
        ) : DecryptionOutcome
    }

    data class KeyBackupBlob(
        val encryptedBlobBase64: String,
        val saltBase64: String,
        val ivBase64: String,
        val keyCount: Int
    )

    // Legacy v1 compatibility payload
    data class EncryptedPayload(
        val ciphertextBase64: String,
        val ivBase64: String
    )

    private val secureRandom = SecureRandom()
    private val keyRings = ConcurrentHashMap<String, MutableList<StoredKeyRecord>>()
    private val fallbackWrapKeys = ConcurrentHashMap<String, SecretKey>()

    fun clearInMemoryForTesting(uid: String? = null) {
        if (uid == null) {
            keyRings.clear()
            fallbackWrapKeys.clear()
        } else {
            keyRings.remove(uid)
            fallbackWrapKeys.remove(uid)
        }
    }

    fun keyIdFromPublicKey(publicKeyBase64: String): String {
        val raw = runCatching { Base64.decode(publicKeyBase64, Base64.NO_WRAP) }
            .getOrElse { publicKeyBase64.toByteArray(Charsets.UTF_8) }
        val hash = MessageDigest.getInstance("SHA-256").digest(raw)
        val hex = hash.take(8).joinToString("") { "%02x".format(it) }
        return "k_$hex"
    }

    suspend fun loadUserKeys(uid: String, prefs: AppPreferences?) {
        if (uid.isBlank() || prefs == null) return
        val fallbackB64 = runCatching { prefs.observeLocalFallbackWrapKey(uid).firstOrNull() }.getOrNull()
        if (!fallbackB64.isNullOrBlank()) {
            runCatching {
                val raw = Base64.decode(fallbackB64, Base64.NO_WRAP)
                if (raw.size == 32) fallbackWrapKeys[uid] = SecretKeySpec(raw, "AES")
            }
        }
        val json = runCatching { prefs.observeE2eeKeyRingJson(uid).firstOrNull() }.getOrNull()
        if (!json.isNullOrBlank()) {
            val parsed = deserializeKeyRing(json)
            if (parsed.isNotEmpty()) {
                synchronized(keyRings) {
                    val existing = keyRings.getOrPut(uid) { mutableListOf() }
                    parsed.forEach { record ->
                        if (existing.none { it.keyId == record.keyId }) {
                            existing.add(record)
                        }
                    }
                }
            }
        }
    }

    suspend fun ensureIdentityKeyPairAsync(uid: String, prefs: AppPreferences?): IdentityKeyInfo? {
        if (uid.isBlank()) return null
        loadUserKeys(uid, prefs)
        val info = ensureIdentityKeyPairInternal(uid)
        persistKeyRing(uid, prefs)
        return info
    }

    fun ensureIdentityKeyPair(uid: String): String? {
        return ensureIdentityKeyPairInternal(uid)?.publicKeyBase64
    }

    fun getPrimaryKeyInfo(uid: String): IdentityKeyInfo? {
        val list = synchronized(keyRings) { keyRings[uid]?.toList() } ?: return null
        val primary = list.firstOrNull { it.isPrimary } ?: list.lastOrNull() ?: return null
        return IdentityKeyInfo(primary.keyId, primary.publicKeyBase64)
    }

    fun getAllLocalKeyInfos(uid: String): List<IdentityKeyInfo> {
        val list = synchronized(keyRings) { keyRings[uid]?.toList() } ?: return emptyList()
        return list.map { IdentityKeyInfo(it.keyId, it.publicKeyBase64) }
    }

    fun getDevicePublicKeysMap(uid: String): Map<String, String> {
        return getAllLocalKeyInfos(uid).associate { it.keyId to it.publicKeyBase64 }
    }

    private fun ensureIdentityKeyPairInternal(uid: String): IdentityKeyInfo? {
        if (uid.isBlank()) return null
        synchronized(keyRings) {
            val list = keyRings.getOrPut(uid) { mutableListOf() }
            val existingPrimary = list.firstOrNull { it.isPrimary } ?: list.lastOrNull()
            if (existingPrimary != null && unwrapPrivateKey(uid, existingPrimary) != null) {
                return IdentityKeyInfo(existingPrimary.keyId, existingPrimary.publicKeyBase64)
            }
        }

        return try {
            val generator = KeyPairGenerator.getInstance("EC")
            generator.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
            val pair = generator.generateKeyPair()
            val pubB64 = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
            val keyId = keyIdFromPublicKey(pubB64)
            val wrapped = wrapPrivateKey(uid, pair.private.encoded) ?: return null
            val record = StoredKeyRecord(
                keyId = keyId,
                publicKeyBase64 = pubB64,
                wrappedPrivateKeyBase64 = wrapped.first,
                wrapIvBase64 = wrapped.second,
                createdAtMs = System.currentTimeMillis(),
                isPrimary = true,
                keyStoreProtected = wrapped.third
            )
            synchronized(keyRings) {
                val list = keyRings.getOrPut(uid) { mutableListOf() }
                for (i in list.indices) {
                    if (list[i].isPrimary) list[i] = list[i].copy(isPrimary = false)
                }
                if (list.none { it.keyId == keyId }) {
                    list.add(record)
                }
            }
            IdentityKeyInfo(keyId, pubB64)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate EC P-256 identity keypair", e)
            null
        }
    }

    private suspend fun persistKeyRing(uid: String, prefs: AppPreferences?) {
        if (prefs == null) return
        val fallbackKey = fallbackWrapKeys[uid]
        if (fallbackKey != null) {
            runCatching {
                prefs.saveLocalFallbackWrapKey(
                    uid,
                    Base64.encodeToString(fallbackKey.encoded, Base64.NO_WRAP)
                )
            }
        }
        val snapshot = synchronized(keyRings) { keyRings[uid]?.toList() ?: emptyList() }
        if (snapshot.isNotEmpty()) {
            runCatching {
                prefs.saveE2eeKeyRingJson(uid, serializeKeyRing(snapshot))
            }
        }
    }

    private fun getOrCreateAndroidMasterWrapKey(uid: String): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val alias = "$MASTER_WRAP_ALIAS_PREFIX$uid"
            if (!keyStore.containsAlias(alias)) {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                generator.init(spec)
                generator.generateKey()
            }
            (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        } catch (_: Exception) {
            null
        }
    }

    private fun getOrCreateFallbackWrapKey(uid: String): SecretKey {
        return fallbackWrapKeys.getOrPut(uid) {
            val bytes = ByteArray(32).also { secureRandom.nextBytes(it) }
            SecretKeySpec(bytes, "AES")
        }
    }

    /**
     * Returns Triple(wrappedPrivateKeyBase64, ivBase64, isKeyStoreProtected)
     */
    private fun wrapPrivateKey(uid: String, pkcs8Bytes: ByteArray): Triple<String, String, Boolean>? {
        val masterKey = getOrCreateAndroidMasterWrapKey(uid)
        val usingKeyStore = masterKey != null
        val wrapKey = masterKey ?: getOrCreateFallbackWrapKey(uid)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, wrapKey)
            val iv = cipher.iv
            val sealed = cipher.doFinal(pkcs8Bytes)
            Triple(
                Base64.encodeToString(sealed, Base64.NO_WRAP),
                Base64.encodeToString(iv, Base64.NO_WRAP),
                usingKeyStore
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to wrap private key", e)
            null
        }
    }

    private fun unwrapPrivateKey(uid: String, record: StoredKeyRecord): PrivateKey? {
        return try {
            val wrapKey: SecretKey = if (record.keyStoreProtected) {
                getOrCreateAndroidMasterWrapKey(uid) ?: return null
            } else {
                fallbackWrapKeys[uid] ?: return null
            }
            val iv = Base64.decode(record.wrapIvBase64, Base64.NO_WRAP)
            val sealed = Base64.decode(record.wrappedPrivateKeyBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, wrapKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val pkcs8 = cipher.doFinal(sealed)
            KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(pkcs8))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to unwrap private key ${record.keyId}: ${e.message}")
            null
        }
    }

    private fun getLegacyAndroidKeyStorePrivateKey(uid: String): PrivateKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val entry = keyStore.getEntry("$LEGACY_ECDH_ALIAS_PREFIX$uid", null) as? KeyStore.PrivateKeyEntry
            entry?.privateKey
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Generates an audited PBKDF2-SHA256 + AES-256-GCM encrypted backup of the user's private keys
     * so they can recover/sync across linked devices or reinstalls without ever exposing raw keys.
     */
    fun exportEncryptedKeyBackup(uid: String, passphrase: String): KeyBackupBlob? {
        if (uid.isBlank() || passphrase.length < 4) return null
        val records = synchronized(keyRings) { keyRings[uid]?.toList() ?: emptyList() }
        if (records.isEmpty()) return null
        return try {
            val arr = JSONArray()
            records.forEach { rec ->
                val priv = unwrapPrivateKey(uid, rec) ?: return@forEach
                val obj = JSONObject().apply {
                    put("keyId", rec.keyId)
                    put("publicKeyBase64", rec.publicKeyBase64)
                    put("privateKeyBase64", Base64.encodeToString(priv.encoded, Base64.NO_WRAP))
                    put("createdAtMs", rec.createdAtMs)
                    put("isPrimary", rec.isPrimary)
                }
                arr.put(obj)
            }
            if (arr.length() == 0) return null

            val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
            val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
            val backupKey = derivePassphraseAesKey(passphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, backupKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD("chatnova-keybackup-v2|$uid".toByteArray(Charsets.UTF_8))
            val encryptedBytes = cipher.doFinal(arr.toString().toByteArray(Charsets.UTF_8))

            KeyBackupBlob(
                encryptedBlobBase64 = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP),
                saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                keyCount = arr.length()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export encrypted key backup", e)
            null
        }
    }

    suspend fun importEncryptedKeyBackup(
        uid: String,
        passphrase: String,
        encryptedBlobBase64: String,
        saltBase64: String,
        ivBase64: String,
        prefs: AppPreferences?
    ): Result<Int> {
        if (uid.isBlank() || passphrase.isBlank()) {
            return Result.failure(IllegalArgumentException("Recovery passphrase required"))
        }
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val blob = Base64.decode(encryptedBlobBase64, Base64.NO_WRAP)
            val backupKey = derivePassphraseAesKey(passphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, backupKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD("chatnova-keybackup-v2|$uid".toByteArray(Charsets.UTF_8))
            val plainJson = String(cipher.doFinal(blob), Charsets.UTF_8)
            val arr = JSONArray(plainJson)

            var importedCount = 0
            synchronized(keyRings) {
                val list = keyRings.getOrPut(uid) { mutableListOf() }
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val pubB64 = obj.getString("publicKeyBase64")
                    val privBytes = Base64.decode(obj.getString("privateKeyBase64"), Base64.NO_WRAP)
                    val keyId = obj.optString("keyId").ifBlank { keyIdFromPublicKey(pubB64) }
                    val createdAt = obj.optLong("createdAtMs", System.currentTimeMillis())
                    val isPrimaryFromBackup = obj.optBoolean("isPrimary", false)
                    if (list.none { it.keyId == keyId }) {
                        val wrapped = wrapPrivateKey(uid, privBytes) ?: continue
                        list.add(
                            StoredKeyRecord(
                                keyId = keyId,
                                publicKeyBase64 = pubB64,
                                wrappedPrivateKeyBase64 = wrapped.first,
                                wrapIvBase64 = wrapped.second,
                                createdAtMs = createdAt,
                                isPrimary = list.isEmpty() || isPrimaryFromBackup,
                                keyStoreProtected = wrapped.third
                            )
                        )
                        importedCount++
                    }
                }
            }
            persistKeyRing(uid, prefs)
            Result.success(importedCount)
        } catch (e: Exception) {
            Log.w(TAG, "Key backup restore failed: ${e.message}")
            Result.failure(IllegalStateException("Incorrect recovery passphrase or corrupted key backup"))
        }
    }

    private fun derivePassphraseAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val secret = factory.generateSecret(spec).encoded
        return SecretKeySpec(secret, "AES")
    }

    /**
     * Encrypts a ChatNova message (1:1 or Group, any messageType) using E2EE v2:
     * - Fresh 256-bit random Content Encryption Key (CEK)
     * - AES-256-GCM authenticated encryption of message payload JSON + optional inline media bytes
     * - Per-device Ephemeral ECDH + HKDF-SHA256 + AES-256-GCM CEK wrapping for every authorized recipient & sender device
     */
    fun encryptEnvelopeV2(
        senderUid: String,
        chatId: String,
        messageId: String,
        recipientPublicKeysByUid: Map<String, List<String>>,
        text: String,
        replyToPreview: String? = null,
        mediaBase64: String? = null,
        attachmentName: String? = null,
        attachmentMimeType: String? = null
    ): EncryptedEnvelopeV2? {
        if (senderUid.isBlank() || chatId.isBlank() || messageId.isBlank()) return null
        val senderKeyInfo = ensureIdentityKeyPairInternal(senderUid) ?: return null

        return try {
            val cek = ByteArray(CEK_BYTES).also { secureRandom.nextBytes(it) }
            val cekSpec = SecretKeySpec(cek, "AES")

            val payloadObj = JSONObject().apply {
                put("v", PROTOCOL_VERSION_V2)
                put("text", text)
                if (!replyToPreview.isNullOrBlank()) put("replyToPreview", replyToPreview)
                if (!attachmentName.isNullOrBlank()) put("attachmentName", attachmentName)
                if (!attachmentMimeType.isNullOrBlank()) put("attachmentMimeType", attachmentMimeType)
            }
            val payloadIv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
            val payloadCipher = Cipher.getInstance("AES/GCM/NoPadding")
            payloadCipher.init(Cipher.ENCRYPT_MODE, cekSpec, GCMParameterSpec(GCM_TAG_BITS, payloadIv))
            payloadCipher.updateAAD("chatnova-msg-v2|$chatId|$messageId|$senderUid".toByteArray(Charsets.UTF_8))
            val payloadCipherBytes = payloadCipher.doFinal(payloadObj.toString().toByteArray(Charsets.UTF_8))

            var mediaCiphertextB64: String? = null
            var mediaIvB64: String? = null
            if (!mediaBase64.isNullOrBlank()) {
                val mediaIv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
                val mediaCipher = Cipher.getInstance("AES/GCM/NoPadding")
                mediaCipher.init(Cipher.ENCRYPT_MODE, cekSpec, GCMParameterSpec(GCM_TAG_BITS, mediaIv))
                mediaCipher.updateAAD("chatnova-media-v2|$chatId|$messageId|$senderUid".toByteArray(Charsets.UTF_8))
                val mediaEncrypted = mediaCipher.doFinal(mediaBase64.toByteArray(Charsets.UTF_8))
                mediaCiphertextB64 = Base64.encodeToString(mediaEncrypted, Base64.NO_WRAP)
                mediaIvB64 = Base64.encodeToString(mediaIv, Base64.NO_WRAP)
            }

            val allTargets = LinkedHashMap<String, List<String>>()
            recipientPublicKeysByUid.forEach { (uid, keys) ->
                val cleanKeys = keys.filter { it.isNotBlank() }.distinct()
                if (cleanKeys.isNotEmpty()) allTargets[uid] = cleanKeys
            }
            val senderKeys = (allTargets[senderUid].orEmpty() +
                getAllLocalKeyInfos(senderUid).map { it.publicKeyBase64 } +
                senderKeyInfo.publicKeyBase64).filter { it.isNotBlank() }.distinct()
            allTargets[senderUid] = senderKeys

            val wrappedKeys = wrapCekForTargets(
                cek = cek,
                contextId = "$chatId|$messageId",
                targetsByUid = allTargets
            ) ?: return null

            EncryptedEnvelopeV2(
                encryptionVersion = PROTOCOL_VERSION_V2,
                senderKeyId = senderKeyInfo.keyId,
                senderPublicKeyBase64 = senderKeyInfo.publicKeyBase64,
                ciphertextBase64 = Base64.encodeToString(payloadCipherBytes, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(payloadIv, Base64.NO_WRAP),
                wrappedKeys = wrappedKeys,
                mediaCiphertextBase64 = mediaCiphertextB64,
                mediaIvBase64 = mediaIvB64
            )
        } catch (e: Exception) {
            Log.e(TAG, "Envelope v2 encryption failed", e)
            null
        }
    }

    fun encryptPreviewV2(
        senderUid: String,
        chatId: String,
        messageId: String,
        recipientPublicKeysByUid: Map<String, List<String>>,
        messageType: String,
        text: String,
        attachmentName: String? = null
    ): EncryptedPreviewV2? {
        if (senderUid.isBlank() || chatId.isBlank() || messageId.isBlank()) return null
        val senderKeyInfo = ensureIdentityKeyPairInternal(senderUid) ?: return null

        return try {
            val cek = ByteArray(CEK_BYTES).also { secureRandom.nextBytes(it) }
            val cekSpec = SecretKeySpec(cek, "AES")

            val previewObj = JSONObject().apply {
                put("v", PROTOCOL_VERSION_V2)
                put("type", messageType)
                put("text", text.take(240))
                if (!attachmentName.isNullOrBlank()) put("attachmentName", attachmentName.take(120))
            }
            val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, cekSpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD("chatnova-preview-v2|$chatId|$messageId|$senderUid".toByteArray(Charsets.UTF_8))
            val cipherBytes = cipher.doFinal(previewObj.toString().toByteArray(Charsets.UTF_8))

            val allTargets = LinkedHashMap<String, List<String>>()
            recipientPublicKeysByUid.forEach { (uid, keys) ->
                val cleanKeys = keys.filter { it.isNotBlank() }.distinct()
                if (cleanKeys.isNotEmpty()) allTargets[uid] = cleanKeys
            }
            val senderKeys = (allTargets[senderUid].orEmpty() +
                getAllLocalKeyInfos(senderUid).map { it.publicKeyBase64 } +
                senderKeyInfo.publicKeyBase64).filter { it.isNotBlank() }.distinct()
            allTargets[senderUid] = senderKeys

            val wrappedKeys = wrapCekForTargets(
                cek = cek,
                contextId = "preview|$chatId|$messageId",
                targetsByUid = allTargets
            ) ?: return null

            EncryptedPreviewV2(
                encryptionVersion = PROTOCOL_VERSION_V2,
                senderKeyId = senderKeyInfo.keyId,
                ciphertextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                wrappedKeys = wrappedKeys
            )
        } catch (e: Exception) {
            Log.e(TAG, "Preview v2 encryption failed", e)
            null
        }
    }

    fun decryptEnvelopeV2(
        myUid: String,
        chatId: String,
        messageId: String,
        senderId: String,
        ciphertextBase64: String,
        ivBase64: String,
        wrappedKeys: Map<String, String>,
        mediaCiphertextBase64: String? = null,
        mediaIvBase64: String? = null
    ): DecryptionOutcome {
        if (myUid.isBlank()) {
            return DecryptionOutcome.Error(DecryptionErrorReason.KEY_NOT_ON_DEVICE, "Not signed in")
        }
        val cek = unwrapCekForUser(
            myUid = myUid,
            contextId = "$chatId|$messageId",
            wrappedKeys = wrappedKeys
        )
        return when (cek) {
            is UnwrapResult.Error -> DecryptionOutcome.Error(cek.reason, cek.message)
            is UnwrapResult.Success -> {
                try {
                    val cekSpec = SecretKeySpec(cek.cekBytes, "AES")
                    val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
                    val cipherBytes = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, cekSpec, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.updateAAD("chatnova-msg-v2|$chatId|$messageId|$senderId".toByteArray(Charsets.UTF_8))
                    val plainJson = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
                    val obj = JSONObject(plainJson)

                    var decryptedMediaB64: String? = null
                    if (!mediaCiphertextBase64.isNullOrBlank() && !mediaIvBase64.isNullOrBlank()) {
                        val mIv = Base64.decode(mediaIvBase64, Base64.NO_WRAP)
                        val mBytes = Base64.decode(mediaCiphertextBase64, Base64.NO_WRAP)
                        val mCipher = Cipher.getInstance("AES/GCM/NoPadding")
                        mCipher.init(Cipher.DECRYPT_MODE, cekSpec, GCMParameterSpec(GCM_TAG_BITS, mIv))
                        mCipher.updateAAD("chatnova-media-v2|$chatId|$messageId|$senderId".toByteArray(Charsets.UTF_8))
                        decryptedMediaB64 = String(mCipher.doFinal(mBytes), Charsets.UTF_8)
                    }

                    DecryptionOutcome.Success(
                        text = obj.optString("text", ""),
                        replyToPreview = obj.optString("replyToPreview").takeIf { it.isNotBlank() },
                        mediaBase64 = decryptedMediaB64,
                        attachmentName = obj.optString("attachmentName").takeIf { it.isNotBlank() },
                        attachmentMimeType = obj.optString("attachmentMimeType").takeIf { it.isNotBlank() }
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Envelope v2 decryption failed for msg=$messageId: ${e.message}")
                    DecryptionOutcome.Error(
                        DecryptionErrorReason.INTEGRITY_FAILED,
                        "Message authentication failed — tap Retry"
                    )
                }
            }
        }
    }

    fun decryptPreviewV2(
        myUid: String,
        chatId: String,
        messageId: String,
        senderId: String,
        ciphertextBase64: String,
        ivBase64: String,
        wrappedKeys: Map<String, String>
    ): DecryptionOutcome {
        if (myUid.isBlank()) {
            return DecryptionOutcome.Error(DecryptionErrorReason.KEY_NOT_ON_DEVICE, "Not signed in")
        }
        val cek = unwrapCekForUser(
            myUid = myUid,
            contextId = "preview|$chatId|$messageId",
            wrappedKeys = wrappedKeys
        )
        return when (cek) {
            is UnwrapResult.Error -> DecryptionOutcome.Error(cek.reason, cek.message)
            is UnwrapResult.Success -> {
                try {
                    val cekSpec = SecretKeySpec(cek.cekBytes, "AES")
                    val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
                    val cipherBytes = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, cekSpec, GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.updateAAD("chatnova-preview-v2|$chatId|$messageId|$senderId".toByteArray(Charsets.UTF_8))
                    val plainJson = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
                    val obj = JSONObject(plainJson)
                    DecryptionOutcome.Success(
                        text = obj.optString("text", ""),
                        attachmentName = obj.optString("attachmentName").takeIf { it.isNotBlank() },
                        messageTypeHint = obj.optString("type").takeIf { it.isNotBlank() }
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Preview v2 decryption failed for chat=$chatId: ${e.message}")
                    DecryptionOutcome.Error(
                        DecryptionErrorReason.INTEGRITY_FAILED,
                        "Unable to verify message preview"
                    )
                }
            }
        }
    }

    private fun wrapCekForTargets(
        cek: ByteArray,
        contextId: String,
        targetsByUid: Map<String, List<String>>
    ): Map<String, String>? {
        return try {
            val ephGen = KeyPairGenerator.getInstance("EC")
            ephGen.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
            val ephPair = ephGen.generateKeyPair()
            val ephPubBytes = ephPair.public.encoded
            val ephPubB64 = Base64.encodeToString(ephPubBytes, Base64.NO_WRAP)

            val wrapped = LinkedHashMap<String, String>()
            val keyFactory = KeyFactory.getInstance("EC")
            for ((targetUid, pubKeys) in targetsByUid) {
                for (pubB64 in pubKeys) {
                    val keyId = keyIdFromPublicKey(pubB64)
                    val mapKey = "$targetUid:$keyId"
                    if (wrapped.containsKey(mapKey)) continue
                    val targetPub: PublicKey = runCatching {
                        keyFactory.generatePublic(X509EncodedKeySpec(Base64.decode(pubB64, Base64.NO_WRAP)))
                    }.getOrNull() ?: continue

                    val agreement = KeyAgreement.getInstance("ECDH")
                    agreement.init(ephPair.private)
                    agreement.doPhase(targetPub, true)
                    val sharedSecret = agreement.generateSecret()
                    val info = "chatnova-wrap-v2|$mapKey|$contextId".toByteArray(Charsets.UTF_8)
                    val kek = hkdfSha256(ikm = sharedSecret, salt = ephPubBytes, info = info, length = 32)
                    val wrapIv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
                    val wrapCipher = Cipher.getInstance("AES/GCM/NoPadding")
                    wrapCipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(GCM_TAG_BITS, wrapIv))
                    wrapCipher.updateAAD("$mapKey|$contextId".toByteArray(Charsets.UTF_8))
                    val wrappedCek = wrapCipher.doFinal(cek)
                    val entry = "$ephPubB64.${Base64.encodeToString(wrapIv, Base64.NO_WRAP)}.${Base64.encodeToString(wrappedCek, Base64.NO_WRAP)}"
                    wrapped[mapKey] = entry
                }
            }
            if (wrapped.isEmpty()) null else wrapped
        } catch (e: Exception) {
            Log.e(TAG, "CEK wrapping failed", e)
            null
        }
    }

    private sealed interface UnwrapResult {
        data class Success(val cekBytes: ByteArray) : UnwrapResult
        data class Error(val reason: DecryptionErrorReason, val message: String) : UnwrapResult
    }

    private fun unwrapCekForUser(
        myUid: String,
        contextId: String,
        wrappedKeys: Map<String, String>
    ): UnwrapResult {
        val myRecords = synchronized(keyRings) { keyRings[myUid]?.toList() ?: emptyList() }
        val userEntries = wrappedKeys.entries.filter { it.key.startsWith("$myUid:") }
        if (userEntries.isEmpty()) {
            return UnwrapResult.Error(
                DecryptionErrorReason.INTEGRITY_FAILED,
                "This message is not addressed to your account"
            )
        }
        if (myRecords.isEmpty()) {
            return UnwrapResult.Error(
                DecryptionErrorReason.KEY_SYNC_REQUIRED,
                "Encryption keys missing on this device — sync or restore keys"
            )
        }

        val keyFactory = KeyFactory.getInstance("EC")
        var matchedAnyKeyId = false
        for (rec in myRecords) {
            val mapKey = "$myUid:${rec.keyId}"
            val entry = wrappedKeys[mapKey] ?: continue
            matchedAnyKeyId = true
            val privKey = unwrapPrivateKey(myUid, rec) ?: continue
            val parts = entry.split('.')
            if (parts.size != 3) continue
            val decryptedCek = runCatching {
                val ephPubBytes = Base64.decode(parts[0], Base64.NO_WRAP)
                val wrapIv = Base64.decode(parts[1], Base64.NO_WRAP)
                val wrappedCek = Base64.decode(parts[2], Base64.NO_WRAP)
                val ephPub = keyFactory.generatePublic(X509EncodedKeySpec(ephPubBytes))

                val agreement = KeyAgreement.getInstance("ECDH")
                agreement.init(privKey)
                agreement.doPhase(ephPub, true)
                val sharedSecret = agreement.generateSecret()
                val info = "chatnova-wrap-v2|$mapKey|$contextId".toByteArray(Charsets.UTF_8)
                val kek = hkdfSha256(ikm = sharedSecret, salt = ephPubBytes, info = info, length = 32)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(GCM_TAG_BITS, wrapIv))
                cipher.updateAAD("$mapKey|$contextId".toByteArray(Charsets.UTF_8))
                cipher.doFinal(wrappedCek)
            }.getOrNull()
            if (decryptedCek != null && decryptedCek.size == CEK_BYTES) {
                return UnwrapResult.Success(decryptedCek)
            }
        }

        return if (!matchedAnyKeyId) {
            UnwrapResult.Error(
                DecryptionErrorReason.KEY_SYNC_REQUIRED,
                "Encrypted for another device — restore or sync keys"
            )
        } else {
            UnwrapResult.Error(
                DecryptionErrorReason.INTEGRITY_FAILED,
                "Unable to verify message encryption key"
            )
        }
    }

    /**
     * RFC 5869 HKDF-SHA256
     */
    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prkMac = Mac.getInstance("HmacSHA256")
        prkMac.init(SecretKeySpec(if (salt.isNotEmpty()) salt else ByteArray(32), "HmacSHA256"))
        val prk = prkMac.doFinal(ikm)

        val out = ByteArrayOutputStream()
        var previous = ByteArray(0)
        var counter = 1
        while (out.size() < length) {
            val expandMac = Mac.getInstance("HmacSHA256")
            expandMac.init(SecretKeySpec(prk, "HmacSHA256"))
            expandMac.update(previous)
            expandMac.update(info)
            expandMac.update(counter.toByte())
            previous = expandMac.doFinal()
            out.write(previous)
            counter++
        }
        return out.toByteArray().copyOf(length)
    }

    // --- Legacy v1 backward compatibility ---
    fun encryptMessage(
        myUid: String,
        peerPublicKeyBase64: String,
        chatId: String,
        plaintext: String
    ): EncryptedPayload? {
        return try {
            ensureIdentityKeyPairInternal(myUid) ?: return null
            val privKey = getAllLocalPrivateKeys(myUid).firstOrNull() ?: return null
            val aesKey = deriveSharedAesKeyV1(privKey, peerPublicKeyBase64, chatId) ?: return null
            val iv = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            EncryptedPayload(
                ciphertextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            )
        } catch (e: Exception) {
            Log.w(TAG, "AES-GCM v1 encryption failed: ${e.message}")
            null
        }
    }

    fun decryptMessage(
        myUid: String,
        peerPublicKeyBase64: String,
        chatId: String,
        ciphertextBase64: String,
        ivBase64: String
    ): String? {
        return decryptMessageV1WithCandidates(
            myUid = myUid,
            candidatePublicKeys = listOf(peerPublicKeyBase64),
            chatId = chatId,
            ciphertextBase64 = ciphertextBase64,
            ivBase64 = ivBase64
        )
    }

    fun decryptMessageV1WithCandidates(
        myUid: String,
        candidatePublicKeys: List<String>,
        chatId: String,
        ciphertextBase64: String,
        ivBase64: String
    ): String? {
        val iv = runCatching { Base64.decode(ivBase64, Base64.NO_WRAP) }.getOrNull() ?: return null
        val cipherBytes = runCatching { Base64.decode(ciphertextBase64, Base64.NO_WRAP) }.getOrNull() ?: return null
        val privateKeys = getAllLocalPrivateKeys(myUid)
        val cleanPubKeys = candidatePublicKeys.filter { it.isNotBlank() }.distinct()
        for (privKey in privateKeys) {
            for (pubB64 in cleanPubKeys) {
                val aesKey = deriveSharedAesKeyV1(privKey, pubB64, chatId) ?: continue
                val decoded = runCatching {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                    String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
                }.getOrNull()
                if (decoded != null) return decoded
            }
        }
        return null
    }

    private fun getAllLocalPrivateKeys(uid: String): List<PrivateKey> {
        val keys = mutableListOf<PrivateKey>()
        val records = synchronized(keyRings) { keyRings[uid]?.toList() ?: emptyList() }
        records.forEach { rec ->
            unwrapPrivateKey(uid, rec)?.let { keys.add(it) }
        }
        getLegacyAndroidKeyStorePrivateKey(uid)?.let { keys.add(it) }
        return keys
    }

    private fun deriveSharedAesKeyV1(privKey: PrivateKey, peerPublicKeyBase64: String, chatId: String): SecretKeySpec? {
        return try {
            val peerBytes = Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP)
            val peerPub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(peerBytes))
            val agreement = KeyAgreement.getInstance("ECDH")
            agreement.init(privKey)
            agreement.doPhase(peerPub, true)
            val sharedSecret = agreement.generateSecret()
            val digest = MessageDigest.getInstance("SHA-256").apply {
                update(sharedSecret)
                update("ChatNova-E2EE-v1:$chatId".toByteArray(Charsets.UTF_8))
            }.digest()
            SecretKeySpec(digest, "AES")
        } catch (_: Exception) {
            null
        }
    }

    private fun serializeKeyRing(records: List<StoredKeyRecord>): String {
        val arr = JSONArray()
        records.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("keyId", r.keyId)
                    put("publicKeyBase64", r.publicKeyBase64)
                    put("wrappedPrivateKeyBase64", r.wrappedPrivateKeyBase64)
                    put("wrapIvBase64", r.wrapIvBase64)
                    put("createdAtMs", r.createdAtMs)
                    put("isPrimary", r.isPrimary)
                    put("keyStoreProtected", r.keyStoreProtected)
                }
            )
        }
        return arr.toString()
    }

    private fun deserializeKeyRing(json: String): List<StoredKeyRecord> {
        return runCatching {
            val arr = JSONArray(json)
            val out = mutableListOf<StoredKeyRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                out.add(
                    StoredKeyRecord(
                        keyId = obj.getString("keyId"),
                        publicKeyBase64 = obj.getString("publicKeyBase64"),
                        wrappedPrivateKeyBase64 = obj.getString("wrappedPrivateKeyBase64"),
                        wrapIvBase64 = obj.getString("wrapIvBase64"),
                        createdAtMs = obj.optLong("createdAtMs", 0L),
                        isPrimary = obj.optBoolean("isPrimary", false),
                        keyStoreProtected = obj.optBoolean("keyStoreProtected", false)
                    )
                )
            }
            out
        }.getOrElse { emptyList() }
    }
}
