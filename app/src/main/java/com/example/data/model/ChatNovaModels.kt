package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val chatNovaId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoBase64: String? = null,
    val avatarHue: Long = 145L,
    val publicKeyBase64: String? = null,
    val activeKeyId: String? = null,
    val devicePublicKeys: Map<String, String> = emptyMap(),
    val phoneHash: String? = null,
    val photoVisibility: String = "EVERYONE",
    val lastSeenVisibility: String = "EVERYONE",
    val aboutVisibility: String = "EVERYONE",
    val discoverable: Boolean = true,
    val online: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "username" to username,
        "chatNovaId" to chatNovaId,
        "displayName" to displayName,
        "bio" to bio,
        "photoBase64" to photoBase64,
        "avatarHue" to avatarHue,
        "publicKeyBase64" to publicKeyBase64,
        "activeKeyId" to activeKeyId,
        "devicePublicKeys" to devicePublicKeys,
        "phoneHash" to phoneHash,
        "photoVisibility" to photoVisibility,
        "lastSeenVisibility" to lastSeenVisibility,
        "aboutVisibility" to aboutVisibility,
        "discoverable" to discoverable,
        "online" to online,
        "showOnlineStatus" to showOnlineStatus,
        "showLastSeen" to showLastSeen,
        "lastSeen" to FieldValue.serverTimestamp(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class PrivateAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val phone: String? = null,
    val twoStepEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val e2eeKeyBackupBlob: String? = null,
    val e2eeKeyBackupSalt: String? = null,
    val e2eeKeyBackupIv: String? = null,
    val e2eeKeyBackupUpdatedAtMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contactUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val chatNovaId: String = "",
    val category: String = "PERSONAL",
    val favorite: Boolean = false,
    val blocked: Boolean = false,
    val muted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeviceSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val platform: String = "Android",
    val keyId: String? = null,
    val publicKeyBase64: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val themeMode: String = "DARK",
    val accentPreset: String = "EMERALD",
    val themePreset: String = "OBSIDIAN_EMERALD",
    val fontScale: Double = 1.0,
    val dataSaver: Boolean = false,
    val aiEnabled: Boolean = true,
    val readReceipts: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val autoTranslateLang: String = "English",
    val statusPrivacyMode: String = "MY_CONTACTS",
    val statusExcludedUids: List<String> = emptyList(),
    val statusIncludedUids: List<String> = emptyList(),
    val mutedStatusAuthorUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmojiGifUserPrefs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val recentEmojis: List<String> = emptyList(),
    val emojiCounts: Map<String, Long> = emptyMap(),
    val recentGifsJson: List<String> = emptyList(),
    val recentStickerIds: List<String> = emptyList(),
    val favoriteStickerIds: List<String> = emptyList(),
    val downloadedPackIds: List<String> = listOf(
        "pack_nova_essentials",
        "pack_neon_moods",
        "pack_animated_vibes"
    ),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserStickerPackDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val author: String = "",
    val description: String = "",
    val animated: Boolean = false,
    val stickersJson: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VaultItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val itemType: String = "NOTE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsernameClaim(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val chatNovaId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val chatType: String = "DIRECT",
    val title: String = "",
    val description: String? = null,
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val createdBy: String = "",
    val category: String = "PERSONAL",
    val lastMessageText: String = "",
    val lastMessageId: String? = null,
    val lastMessageEncrypted: Boolean = false,
    val lastMessageEncryptionVersion: Int = 1,
    val lastMessageSenderKeyId: String? = null,
    val lastMessageCiphertextBase64: String? = null,
    val lastMessageIvBase64: String? = null,
    val lastMessageWrappedKeys: Map<String, String> = emptyMap(),
    val lastMessageSenderId: String? = null,
    val lastMessageSenderName: String? = null,
    val lastMessageType: String = "TEXT",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val lastMessageDeliveredToUids: List<String> = emptyList(),
    val lastMessageReadByUids: List<String> = emptyList(),
    val pinnedMessageId: String? = null,
    val disappearingSeconds: Long = 0L,
    val onlyAdminsCanSend: Boolean = false,
    val onlyAdminsCanEditInfo: Boolean = true,
    val favoriteByUids: List<String> = emptyList(),
    val pinnedByUids: List<String> = emptyList(),
    val mutedByUids: List<String> = emptyList(),
    val archivedByUids: List<String> = emptyList(),
    val unreadByUids: List<String> = emptyList(),
    val typingByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatActivityStatus(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val userId: String = "",
    val memberUids: List<String> = emptyList(),
    val typing: Boolean = false,
    val recording: Boolean = false,
    val lastActivityEpochMs: Long = 0L,
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val encrypted: Boolean = false,
    val encryptionVersion: Int = 1,
    val senderKeyId: String? = null,
    val senderPublicKeyBase64: String? = null,
    val ciphertextBase64: String? = null,
    val ivBase64: String? = null,
    val wrappedKeys: Map<String, String> = emptyMap(),
    val mediaCiphertextBase64: String? = null,
    val mediaIvBase64: String? = null,
    val messageType: String = "TEXT",
    val replyToId: String? = null,
    val replyToPreview: String? = null,
    val mediaBase64: String? = null,
    val mediaUrl: String? = null,
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val attachmentSizeBytes: Long = 0L,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val edited: Boolean = false,
    val deletedForEveryone: Boolean = false,
    val viewOnce: Boolean = false,
    val viewedByUids: List<String> = emptyList(),
    val deliveredToUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    val starredByUids: List<String> = emptyList(),
    val reactionsList: List<String> = emptyList(),
    val expiresAtEpochMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageReactionRecord(
    @DocumentId val id: String = "",
    val messageId: String = "",
    val chatId: String = "",
    val memberUids: List<String> = emptyList(),
    val userId: String = "",
    val userName: String = "",
    val userPhotoBase64: String? = null,
    val emoji: String = "",
    val reactedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatPoll(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val question: String = "",
    val options: List<String> = emptyList(),
    val voteEntries: List<String> = emptyList(),
    val closed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatEvent(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val description: String? = null,
    val location: String? = null,
    val eventTimeEpochMs: Long = 0L,
    val attendeeUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Community(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val ownerId: String = "",
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val linkedChatIds: List<String> = emptyList(),
    val announcementText: String = "",
    val discoverable: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorPhotoBase64: String? = null,
    val statusType: String = "TEXT",
    val caption: String = "",
    val backgroundColorHex: String = "#0B3B24",
    val backgroundColorEndHex: String? = null,
    val textColorHex: String = "#FFFFFF",
    val fontStyle: String = "MODERN",
    val textAlignment: String = "CENTER",
    val stickerTag: String? = null,
    val mediaBase64: String? = null,
    val mediaUrl: String? = null,
    val storagePath: String? = null,
    val mediaChunkCount: Int = 0,
    val durationSeconds: Int = 6,
    val batchId: String = "",
    val slideOrder: Int = 0,
    val visibility: String = "CONTACTS_SCOPED",
    val privacyMode: String = "MY_CONTACTS",
    val allowedViewerUids: List<String> = emptyList(),
    val excludedUids: List<String> = emptyList(),
    val viewerUids: List<String> = emptyList(),
    val reactionList: List<String> = emptyList(),
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusViewerRecord(
    @DocumentId val id: String = "",
    val statusId: String = "",
    val authorId: String = "",
    val viewerUid: String = "",
    val viewerName: String = "",
    val viewerPhotoBase64: String? = null,
    val reactionEmoji: String? = null,
    val viewedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusMediaChunk(
    @DocumentId val id: String = "",
    val statusId: String = "",
    val authorId: String = "",
    val allowedViewerUids: List<String> = emptyList(),
    val chunkIndex: Int = 0,
    val dataBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val participantUids: List<String> = emptyList(),
    val callType: String = "AUDIO",
    val status: String = "RINGING",
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val iceCandidates: List<String> = emptyList(),
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduledMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chatId: String = "",
    val chatTitle: String = "",
    val text: String = "",
    val scheduledAtEpochMs: Long = 0L,
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderId: String? = null,
    val title: String = "",
    val body: String = "",
    val category: String = "MESSAGE",
    val relatedId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PhoneDirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val phoneHash: String = "",
    val displayName: String = "",
    val username: String = "",
    val chatNovaId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class MatchedPhoneContact(
    val deviceName: String,
    val phoneDisplay: String,
    val profile: UserProfile
)

data class UnmatchedPhoneContact(
    val deviceName: String,
    val phoneDisplay: String
)

data class ContactSyncResult(
    val matched: List<MatchedPhoneContact> = emptyList(),
    val unmatchedToInvite: List<UnmatchedPhoneContact> = emptyList(),
    val syncedAtEpochMs: Long = System.currentTimeMillis()
)

data class StatusDraftSlide(
    val localId: String = java.util.UUID.randomUUID().toString(),
    val statusType: String = "IMAGE",
    val mediaUri: android.net.Uri? = null,
    val bitmapBase64: String? = null,
    val voiceBase64: String? = null,
    val videoThumbnailBase64: String? = null,
    val durationSeconds: Int = 6,
    val caption: String = "",
    val backgroundColorHex: String = "#0B3B24",
    val backgroundColorEndHex: String? = "#04160D",
    val textColorHex: String = "#FFFFFF",
    val fontStyle: String = "MODERN",
    val textAlignment: String = "CENTER",
    val stickerTag: String? = null,
    val rotationDegrees: Int = 0,
    val cropRatioLabel: String = "Original"
)

data class StatusUploadProgress(
    val isUploading: Boolean = false,
    val currentSlide: Int = 0,
    val totalSlides: Int = 0,
    val progress: Float = 0f,
    val statusLabel: String = "",
    val errorMessage: String? = null
)

data class EmojiEntry(
    val emoji: String,
    val name: String,
    val category: String,
    val keywords: String,
    val supportsSkinTone: Boolean = false
)

data class GifItem(
    val id: String,
    val title: String,
    val previewUrl: String,
    val gifUrl: String,
    val width: Int = 240,
    val height: Int = 240,
    val category: String = "Trending"
)

data class StickerItem(
    val id: String,
    val packId: String,
    val label: String,
    val emojiFallback: String,
    val imageUrl: String? = null,
    val imageBase64: String? = null,
    val accentHex: String = "#00E676",
    val animated: Boolean = false
)

data class StickerPack(
    val id: String,
    val title: String,
    val author: String,
    val description: String,
    val animated: Boolean = false,
    val builtIn: Boolean = true,
    val stickers: List<StickerItem> = emptyList()
)
