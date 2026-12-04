package com.example.core

import com.example.data.model.ChatActivityStatus
import com.example.data.model.ChatThread
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp

enum class MessageReceiptState {
    SENT,
    DELIVERED,
    READ
}

enum class HeaderPresenceKind {
    RECORDING,
    TYPING,
    GROUP_MEMBERS,
    ONLINE,
    LAST_SEEN,
    INFO
}

data class HeaderPresenceStatus(
    val kind: HeaderPresenceKind,
    val text: String,
    val isHighlighted: Boolean
)

object ChatActivityResolver {
    const val ACTIVITY_TTL_MS = 10_000L
    const val TYPING_DEBOUNCE_MS = 350L
    const val TYPING_IDLE_TIMEOUT_MS = 3_500L
    const val HEARTBEAT_INTERVAL_MS = 4_000L

    fun resolveReceiptState(
        memberUids: List<String>,
        senderId: String,
        currentUserId: String,
        deliveredToUids: List<String>,
        readByUids: List<String>
    ): MessageReceiptState {
        val peerIds = memberUids.filter { it != senderId && it != currentUserId }
        val isRead = peerIds.isNotEmpty() && peerIds.any { it in readByUids }
        val isDelivered = peerIds.isNotEmpty() && peerIds.any { it in deliveredToUids }
        return when {
            isRead -> MessageReceiptState.READ
            isDelivered -> MessageReceiptState.DELIVERED
            else -> MessageReceiptState.SENT
        }
    }

    fun isActivityActive(
        status: ChatActivityStatus,
        currentUserId: String,
        nowEpochMs: Long,
        staleThresholdMs: Long = ACTIVITY_TTL_MS
    ): Boolean {
        if (status.userId.isBlank() || status.userId == currentUserId) return false
        if (!status.typing && !status.recording) return false
        if (status.expiresAtEpochMs > 0L && nowEpochMs > status.expiresAtEpochMs) {
            return false
        }
        if (status.lastActivityEpochMs > 0L && (nowEpochMs - status.lastActivityEpochMs) > staleThresholdMs) {
            return false
        }
        if (status.expiresAtEpochMs <= 0L && status.lastActivityEpochMs <= 0L) {
            return false
        }
        return true
    }

    fun resolveHeaderStatus(
        chat: ChatThread?,
        currentUserId: String,
        activities: List<ChatActivityStatus>,
        participantNames: Map<String, String>,
        peerUser: UserProfile?,
        nowEpochMs: Long,
        isNetworkOnline: Boolean = true,
        lastSeenFormatter: (Timestamp) -> String = { "" }
    ): HeaderPresenceStatus {
        val active = if (isNetworkOnline) {
            activities.filter { isActivityActive(it, currentUserId, nowEpochMs) }
        } else {
            emptyList()
        }

        val recordingPeers = active
            .filter { it.recording }
            .distinctBy { it.userId }
        val typingPeers = active
            .filter { it.typing }
            .distinctBy { it.userId }

        val isGroup = chat?.chatType == "GROUP"

        if (recordingPeers.isNotEmpty()) {
            val text = formatRecordingText(
                isGroup = isGroup,
                userIds = recordingPeers.map { it.userId },
                participantNames = participantNames
            )
            return HeaderPresenceStatus(
                kind = HeaderPresenceKind.RECORDING,
                text = text,
                isHighlighted = true
            )
        }

        if (typingPeers.isNotEmpty()) {
            val text = formatTypingText(
                isGroup = isGroup,
                userIds = typingPeers.map { it.userId },
                participantNames = participantNames
            )
            return HeaderPresenceStatus(
                kind = HeaderPresenceKind.TYPING,
                text = text,
                isHighlighted = true
            )
        }

        if (isGroup && chat != null) {
            return HeaderPresenceStatus(
                kind = HeaderPresenceKind.GROUP_MEMBERS,
                text = "${chat.memberUids.size} members",
                isHighlighted = false
            )
        }

        val isOnline = chat?.chatType == "DIRECT" && peerUser?.online == true && peerUser.showOnlineStatus
        if (isOnline) {
            return HeaderPresenceStatus(
                kind = HeaderPresenceKind.ONLINE,
                text = "Online",
                isHighlighted = true
            )
        }

        val lastSeen = peerUser?.lastSeen
        if (peerUser?.showLastSeen == true && lastSeen != null) {
            val formatted = lastSeenFormatter(lastSeen)
            if (formatted.isNotBlank()) {
                return HeaderPresenceStatus(
                    kind = HeaderPresenceKind.LAST_SEEN,
                    text = "Last seen $formatted",
                    isHighlighted = false
                )
            }
        }

        return HeaderPresenceStatus(
            kind = HeaderPresenceKind.INFO,
            text = "Tap for info",
            isHighlighted = false
        )
    }

    fun formatTypingText(
        isGroup: Boolean,
        userIds: List<String>,
        participantNames: Map<String, String>
    ): String {
        if (!isGroup || userIds.isEmpty()) return "Typing..."
        val names = userIds.map { resolveDisplayName(it, participantNames) }
        return when (names.size) {
            1 -> "${names[0]} is typing..."
            2 -> "${names[0]} and ${names[1]} are typing..."
            else -> "${names[0]} and ${names.size - 1} others are typing..."
        }
    }

    fun formatRecordingText(
        isGroup: Boolean,
        userIds: List<String>,
        participantNames: Map<String, String>
    ): String {
        if (!isGroup || userIds.isEmpty()) return "Recording voice message..."
        val names = userIds.map { resolveDisplayName(it, participantNames) }
        return when (names.size) {
            1 -> "${names[0]} is recording a voice message..."
            2 -> "${names[0]} and ${names[1]} are recording a voice message..."
            else -> "${names[0]} and ${names.size - 1} others are recording a voice message..."
        }
    }

    private fun resolveDisplayName(uid: String, participantNames: Map<String, String>): String {
        val raw = participantNames[uid]?.trim().orEmpty()
        return if (raw.isNotEmpty()) raw else "Member"
    }
}
