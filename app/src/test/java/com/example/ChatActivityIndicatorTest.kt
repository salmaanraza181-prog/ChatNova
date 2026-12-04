package com.example

import com.example.core.ChatActivityResolver
import com.example.core.HeaderPresenceKind
import com.example.data.model.ChatActivityStatus
import com.example.data.model.ChatThread
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatActivityIndicatorTest {

    private val userA = "uid_alice"
    private val userB = "uid_bob"
    private val userC = "uid_charlie"
    private val userD = "uid_david"

    private val directChat = ChatThread(
        id = "dm_alice_bob",
        chatType = "DIRECT",
        title = "Alice",
        memberUids = listOf(userA, userB)
    )

    private val groupChat = ChatThread(
        id = "grp_study",
        chatType = "GROUP",
        title = "Study Group",
        memberUids = listOf(userA, userB, userC, userD)
    )

    private val peerAlice = UserProfile(
        userId = userA,
        displayName = "Ali",
        online = true,
        showOnlineStatus = true,
        showLastSeen = true,
        lastSeen = Timestamp(Date(1_700_000_000_000L))
    )

    private val participantNames = mapOf(
        userA to "Ali",
        userB to "Bob",
        userC to "Ahmed",
        userD to "Sara"
    )

    @Test
    fun `1_directChat_userATypes_userBSeesTyping_userADoesNotSeeOwnTyping`() {
        val now = 1_700_000_010_000L
        val activities = listOf(
            ChatActivityStatus(
                chatId = directChat.id,
                userId = userA,
                memberUids = directChat.memberUids,
                typing = true,
                recording = false,
                lastActivityEpochMs = now - 500L,
                expiresAtEpochMs = now + 9_500L
            )
        )

        // User B sees "Typing..."
        val bobStatus = ChatActivityResolver.resolveHeaderStatus(
            chat = directChat,
            currentUserId = userB,
            activities = activities,
            participantNames = participantNames,
            peerUser = peerAlice,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.TYPING, bobStatus.kind)
        assertEquals("Typing...", bobStatus.text)
        assertTrue(bobStatus.isHighlighted)

        // User A must NEVER see their own typing status
        val aliceStatus = ChatActivityResolver.resolveHeaderStatus(
            chat = directChat,
            currentUserId = userA,
            activities = activities,
            participantNames = participantNames,
            peerUser = peerAlice.copy(userId = userB, displayName = "Bob", online = true),
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.ONLINE, aliceStatus.kind)
        assertEquals("Online", aliceStatus.text)
    }

    @Test
    fun `2_userAStopsTyping_indicatorHidesAndFallsBackToOnline`() {
        val now = 1_700_000_020_000L
        val stoppedActivities = listOf(
            ChatActivityStatus(
                chatId = directChat.id,
                userId = userA,
                memberUids = directChat.memberUids,
                typing = false,
                recording = false,
                lastActivityEpochMs = now,
                expiresAtEpochMs = 0L
            )
        )

        val status = ChatActivityResolver.resolveHeaderStatus(
            chat = directChat,
            currentUserId = userB,
            activities = stoppedActivities,
            participantNames = participantNames,
            peerUser = peerAlice,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.ONLINE, status.kind)
        assertEquals("Online", status.text)
    }

    @Test
    fun `3_userASendsMessage_emptyActivityListHidesTypingImmediately`() {
        val now = 1_700_000_030_000L
        val offlinePeer = peerAlice.copy(online = false, showLastSeen = true)
        val status = ChatActivityResolver.resolveHeaderStatus(
            chat = directChat,
            currentUserId = userB,
            activities = emptyList(),
            participantNames = participantNames,
            peerUser = offlinePeer,
            nowEpochMs = now,
            lastSeenFormatter = { "9:41 PM" }
        )
        assertEquals(HeaderPresenceKind.LAST_SEEN, status.kind)
        assertEquals("Last seen 9:41 PM", status.text)
        assertFalse(status.isHighlighted)
    }

    @Test
    fun `4_voiceRecordingActive_userBSeesRecordingIndicatorWithPriorityOverTyping`() {
        val now = 1_700_000_040_000L
        val activities = listOf(
            ChatActivityStatus(
                chatId = directChat.id,
                userId = userA,
                memberUids = directChat.memberUids,
                typing = true,
                recording = true,
                lastActivityEpochMs = now - 200L,
                expiresAtEpochMs = now + 9_800L
            )
        )

        val status = ChatActivityResolver.resolveHeaderStatus(
            chat = directChat,
            currentUserId = userB,
            activities = activities,
            participantNames = participantNames,
            peerUser = peerAlice,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.RECORDING, status.kind)
        assertEquals("Recording voice message...", status.text)
        assertTrue(status.isHighlighted)
    }

    @Test
    fun `5_and_6_and_7_recordingClearedOnSendCancelFailOrLeaveConversation`() {
        val now = 1_700_000_050_000L
        val cleared = ChatActivityStatus(
            chatId = directChat.id,
            userId = userA,
            memberUids = directChat.memberUids,
            typing = false,
            recording = false,
            lastActivityEpochMs = now,
            expiresAtEpochMs = 0L
        )

        assertFalse(ChatActivityResolver.isActivityActive(cleared, userB, now))
        val statusAfterClear = ChatActivityResolver.resolveHeaderStatus(
            chat = directChat,
            currentUserId = userB,
            activities = listOf(cleared),
            participantNames = participantNames,
            peerUser = peerAlice,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.ONLINE, statusAfterClear.kind)
    }

    @Test
    fun `8_groupChat_formatsOneTwoThreeParticipantsAndPrioritizesRecordingOverTyping`() {
        val now = 1_700_000_060_000L

        // Single participant typing
        val oneTyping = listOf(
            ChatActivityStatus(
                chatId = groupChat.id,
                userId = userA,
                memberUids = groupChat.memberUids,
                typing = true,
                lastActivityEpochMs = now,
                expiresAtEpochMs = now + 10_000L
            )
        )
        val statusOneTyping = ChatActivityResolver.resolveHeaderStatus(
            chat = groupChat,
            currentUserId = userB,
            activities = oneTyping,
            participantNames = participantNames,
            peerUser = null,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.TYPING, statusOneTyping.kind)
        assertEquals("Ali is typing...", statusOneTyping.text)

        // Two participants typing
        val twoTyping = oneTyping + ChatActivityStatus(
            chatId = groupChat.id,
            userId = userC,
            memberUids = groupChat.memberUids,
            typing = true,
            lastActivityEpochMs = now,
            expiresAtEpochMs = now + 10_000L
        )
        val statusTwoTyping = ChatActivityResolver.resolveHeaderStatus(
            chat = groupChat,
            currentUserId = userB,
            activities = twoTyping,
            participantNames = participantNames,
            peerUser = null,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.TYPING, statusTwoTyping.kind)
        assertEquals("Ali and Ahmed are typing...", statusTwoTyping.text)

        // Three participants typing
        val threeTyping = twoTyping + ChatActivityStatus(
            chatId = groupChat.id,
            userId = userD,
            memberUids = groupChat.memberUids,
            typing = true,
            lastActivityEpochMs = now,
            expiresAtEpochMs = now + 10_000L
        )
        val statusThreeTyping = ChatActivityResolver.resolveHeaderStatus(
            chat = groupChat,
            currentUserId = userB,
            activities = threeTyping,
            participantNames = participantNames,
            peerUser = null,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.TYPING, statusThreeTyping.kind)
        assertEquals("Ali and 2 others are typing...", statusThreeTyping.text)

        // Simultaneous typing + recording in group -> recording wins!
        val mixedWithRecording = twoTyping + ChatActivityStatus(
            chatId = groupChat.id,
            userId = userC,
            memberUids = groupChat.memberUids,
            typing = false,
            recording = true,
            lastActivityEpochMs = now,
            expiresAtEpochMs = now + 10_000L
        )
        val statusRecording = ChatActivityResolver.resolveHeaderStatus(
            chat = groupChat,
            currentUserId = userB,
            activities = mixedWithRecording,
            participantNames = participantNames,
            peerUser = null,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.RECORDING, statusRecording.kind)
        assertEquals("Ahmed is recording a voice message...", statusRecording.text)

        // Fallback when no activity in group -> member count
        val idleGroup = ChatActivityResolver.resolveHeaderStatus(
            chat = groupChat,
            currentUserId = userB,
            activities = emptyList(),
            participantNames = participantNames,
            peerUser = null,
            nowEpochMs = now
        )
        assertEquals(HeaderPresenceKind.GROUP_MEMBERS, idleGroup.kind)
        assertEquals("4 members", idleGroup.text)
    }

    @Test
    fun `9_unexpectedDisconnect_staleIndicatorExpiresAutomaticallyAndOfflineHidesActivity`() {
        val sentAt = 1_700_000_070_000L
        val staleRecord = ChatActivityStatus(
            chatId = directChat.id,
            userId = userA,
            memberUids = directChat.memberUids,
            typing = true,
            recording = false,
            lastActivityEpochMs = sentAt,
            expiresAtEpochMs = sentAt + ChatActivityResolver.ACTIVITY_TTL_MS
        )

        // Active before expiration
        assertTrue(ChatActivityResolver.isActivityActive(staleRecord, userB, sentAt + 5_000L))

        // Automatically expired after TTL without needing explicit delete write
        val expiredNow = sentAt + ChatActivityResolver.ACTIVITY_TTL_MS + 1_000L
        assertFalse(ChatActivityResolver.isActivityActive(staleRecord, userB, expiredNow))

        val resolvedAfterExpiry = ChatActivityResolver.resolveHeaderStatus(
            chat = directChat,
            currentUserId = userB,
            activities = listOf(staleRecord),
            participantNames = participantNames,
            peerUser = peerAlice,
            nowEpochMs = expiredNow
        )
        assertEquals(HeaderPresenceKind.ONLINE, resolvedAfterExpiry.kind)

        // When local device goes offline, cached peer activity is hidden immediately
        val resolvedWhenOffline = ChatActivityResolver.resolveHeaderStatus(
            chat = directChat,
            currentUserId = userB,
            activities = listOf(staleRecord),
            participantNames = participantNames,
            peerUser = peerAlice,
            nowEpochMs = sentAt + 2_000L,
            isNetworkOnline = false
        )
        assertEquals(HeaderPresenceKind.ONLINE, resolvedWhenOffline.kind)
    }
}
