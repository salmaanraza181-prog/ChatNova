package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.ChatActivityResolver
import com.example.core.E2EECryptoManager
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CallSession
import com.example.data.model.ChatActivityStatus
import com.example.data.model.ChatEvent
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPoll
import com.example.data.model.ChatThread
import com.example.data.model.Community
import com.example.data.model.MessageReactionRecord
import com.example.data.model.NotificationItem
import com.example.data.model.ScheduledMessage
import com.example.data.model.StatusUpdate
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        private val VALID_MESSAGE_TYPES = setOf(
            "TEXT", "IMAGE", "VIDEO", "VOICE_NOTE", "DOCUMENT",
            "POLL", "EVENT", "LOCATION", "AI_STICKER", "GIF", "STICKER"
        )
        private val VALID_CHAT_CATEGORIES = setOf(
            "PERSONAL", "FAMILY", "FRIENDS", "WORK", "GROUPS", "IMPORTANT"
        )
        private val VALID_TOGGLE_FIELDS = setOf(
            "favoriteByUids", "pinnedByUids", "mutedByUids", "archivedByUids"
        )
        private val VALID_CROSS_USER_NOTIF_CATEGORIES = setOf(
            "STATUS_REPLY", "STATUS_REACTION", "MESSAGE", "CALL"
        )
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeChats(uid: String): Flow<List<ChatThread>> = flow {
        requireUserId()
        val query = db.collection("chats").whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "chats")
                    }
                    throw error
                }
        )
    }

    fun observeMessages(uid: String, chatId: String): Flow<List<ChatMessage>> = flow {
        requireUserId()
        val path = "chats/$chatId/messages"
        val query = db.collection("chats").document(chatId)
            .collection("messages")
            .whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    val nowMs = System.currentTimeMillis()
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { msg -> msg.expiresAtEpochMs == null || msg.expiresAtEpochMs > nowMs }
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePolls(uid: String, chatId: String): Flow<List<ChatPoll>> = flow {
        requireUserId()
        val query = db.collection("chats").document(chatId)
            .collection("polls")
            .whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { it.toObjects(ChatPoll::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "chats/$chatId/polls")
                    }
                    throw error
                }
        )
    }

    fun observeEvents(uid: String, chatId: String): Flow<List<ChatEvent>> = flow {
        requireUserId()
        val query = db.collection("chats").document(chatId)
            .collection("events")
            .whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { it.toObjects(ChatEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "chats/$chatId/events")
                    }
                    throw error
                }
        )
    }

    fun observeChatActivity(uid: String, chatId: String): Flow<List<ChatActivityStatus>> = flow {
        requireUserId()
        val path = "chats/$chatId/activity"
        val query = db.collection("chats").document(chatId)
            .collection("activity")
            .whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChatActivityStatus::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCommunities(uid: String): Flow<List<Community>> = flow {
        requireUserId()
        val query = db.collection("communities").whereEqualTo("discoverable", true)
        emitAll(
            query.snapshots()
                .map { it.toObjects(Community::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "communities")
                    }
                    throw error
                }
        )
    }

    fun observeStatuses(uid: String): Flow<List<StatusUpdate>> = flow {
        requireUserId()
        val query = db.collection("statuses").whereArrayContains("allowedViewerUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtEpochMs > now }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "statuses")
                    }
                    throw error
                }
        )
    }

    fun observeCalls(uid: String): Flow<List<CallSession>> = flow {
        requireUserId()
        val query = db.collection("calls").whereArrayContains("participantUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "calls")
                    }
                    throw error
                }
        )
    }

    fun observeScheduledMessages(uid: String): Flow<List<ScheduledMessage>> = flow {
        requireUserId()
        val query = db.collection("scheduled_messages").whereEqualTo("userId", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ScheduledMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.scheduledAtEpochMs }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "scheduled_messages")
                    }
                    throw error
                }
        )
    }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> = flow {
        requireUserId()
        val query = db.collection("notifications").whereEqualTo("userId", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "notifications")
                    }
                    throw error
                }
        )
    }

    suspend fun getOrCreateDirectChat(myProfile: UserProfile, peer: UserProfile): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (peer.userId.isBlank() || peer.userId == uid) {
            return Result.failure(IllegalArgumentException("Cannot start a direct chat with yourself."))
        }
        val sortedIds = listOf(uid, peer.userId).sorted()
        val chatId = "dm_${sortedIds[0].take(16)}_${sortedIds[1].take(16)}"
        val path = "chats/$chatId"
        return try {
            val existingChats = db.collection("chats")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val existingDm = existingChats.firstOrNull {
                it.chatType == "DIRECT" && peer.userId in it.memberUids
            }
            if (existingDm != null) {
                return Result.success(existingDm.id)
            }

            val peerTitle = peer.displayName.trim().ifBlank { "ChatNova User" }.take(80)
            val myName = myProfile.displayName.trim().ifBlank { "ChatNova User" }.take(60)
            db.document(path).set(
                mapOf(
                    "chatType" to "DIRECT",
                    "title" to peerTitle,
                    "memberUids" to sortedIds,
                    "adminUids" to sortedIds,
                    "createdBy" to uid,
                    "category" to "PERSONAL",
                    "lastMessageText" to "Conversation started",
                    "lastMessageSenderId" to uid,
                    "lastMessageSenderName" to myName,
                    "lastMessageType" to "TEXT",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "disappearingSeconds" to 0L,
                    "onlyAdminsCanSend" to false,
                    "onlyAdminsCanEditInfo" to true,
                    "favoriteByUids" to emptyList<String>(),
                    "pinnedByUids" to emptyList<String>(),
                    "mutedByUids" to emptyList<String>(),
                    "archivedByUids" to emptyList<String>(),
                    "unreadByUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        title: String,
        description: String,
        memberUids: List<String>,
        creatorName: String,
        category: String = "GROUPS"
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val chatId = "grp_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val path = "chats/$chatId"
        val finalMembers = (memberUids + uid).distinct().take(50)
        return try {
            db.document(path).set(
                mapOf(
                    "chatType" to "GROUP",
                    "title" to title.trim().ifBlank { "New Group" }.take(80),
                    "description" to description.trim().take(300),
                    "memberUids" to finalMembers,
                    "adminUids" to listOf(uid),
                    "createdBy" to uid,
                    "category" to category,
                    "lastMessageText" to "Group created by $creatorName",
                    "lastMessageSenderId" to uid,
                    "lastMessageSenderName" to creatorName.take(60),
                    "lastMessageType" to "TEXT",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "disappearingSeconds" to 0L,
                    "onlyAdminsCanSend" to false,
                    "onlyAdminsCanEditInfo" to true,
                    "favoriteByUids" to emptyList<String>(),
                    "pinnedByUids" to emptyList<String>(),
                    "mutedByUids" to emptyList<String>(),
                    "archivedByUids" to emptyList<String>(),
                    "unreadByUids" to finalMembers.filter { it != uid },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun resolveParticipantPublicKeys(
        memberUids: List<String>,
        providedKeys: Map<String, List<String>>,
        legacyPeerKey: String? = null,
        myUid: String
    ): Map<String, List<String>> {
        val resolved = LinkedHashMap<String, MutableList<String>>()
        providedKeys.forEach { (uid, keys) ->
            val clean = keys.filter { it.isNotBlank() }.distinct().toMutableList()
            if (clean.isNotEmpty()) resolved[uid] = clean
        }
        if (!legacyPeerKey.isNullOrBlank()) {
            val peerUid = memberUids.firstOrNull { it != myUid }
            if (peerUid != null) {
                val list = resolved.getOrPut(peerUid) { mutableListOf() }
                if (legacyPeerKey !in list) list.add(legacyPeerKey)
            }
        }
        val missingOrSelf = memberUids.filter { uid ->
            uid == myUid || resolved[uid].isNullOrEmpty()
        }.distinct()
        for (targetUid in missingOrSelf) {
            runCatching {
                val snap = db.collection("users").document(targetUid).get().await()
                val profile = snap.toObject(UserProfile::class.java)
                if (profile != null) {
                    val list = resolved.getOrPut(targetUid) { mutableListOf() }
                    profile.devicePublicKeys.values.forEach { k ->
                        if (k.isNotBlank() && k !in list) list.add(k)
                    }
                    profile.publicKeyBase64?.takeIf { it.isNotBlank() && it !in list }?.let { list.add(it) }
                }
            }
        }
        val localKeys = E2EECryptoManager.getAllLocalKeyInfos(myUid).map { it.publicKeyBase64 }
        if (localKeys.isNotEmpty()) {
            val selfList = resolved.getOrPut(myUid) { mutableListOf() }
            localKeys.forEach { k -> if (k !in selfList) selfList.add(k) }
        }
        return resolved
    }

    suspend fun sendMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        messageType: String = "TEXT",
        peerPublicKeyBase64: String? = null,
        participantPublicKeysByUid: Map<String, List<String>> = emptyMap(),
        replyTo: ChatMessage? = null,
        mediaBase64: String? = null,
        mediaUrl: String? = null,
        attachmentName: String? = null,
        attachmentMimeType: String? = null,
        attachmentSizeBytes: Long = 0L,
        latitude: Double? = null,
        longitude: Double? = null,
        viewOnce: Boolean = false,
        replyToPreviewOverride: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (chat.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid conversation"))
        }
        val safeMembers = chat.memberUids.filter { it.isNotBlank() }.distinct().take(50)
        if (uid !in safeMembers) {
            return Result.failure(IllegalStateException("You are not a member of this conversation"))
        }
        if (chat.chatType == "GROUP" && chat.onlyAdminsCanSend && uid !in chat.adminUids) {
            return Result.failure(IllegalStateException("Only group admins can send messages in this group"))
        }
        val safeMessageType = if (messageType in VALID_MESSAGE_TYPES) messageType else "TEXT"
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val msgPath = "chats/${chat.id}/messages/$msgId"
        val safeSenderName = senderName.trim().ifBlank { "ChatNova User" }.take(60)
        return try {
            val cleanText = text.trim().take(4000)
            val safeMedia = mediaBase64?.take(350000)
            val safeReplyPreview = (replyToPreviewOverride ?: replyTo?.text?.takeIf { !replyTo.encrypted })
                ?.trim()
                ?.take(200)
                ?.takeIf { it.isNotBlank() }

            val participantKeys = resolveParticipantPublicKeys(
                memberUids = safeMembers,
                providedKeys = participantPublicKeysByUid,
                legacyPeerKey = peerPublicKeyBase64,
                myUid = uid
            )

            val envelope = E2EECryptoManager.encryptEnvelopeV2(
                senderUid = uid,
                chatId = chat.id,
                messageId = msgId,
                recipientPublicKeysByUid = participantKeys,
                text = cleanText,
                replyToPreview = safeReplyPreview,
                mediaBase64 = safeMedia,
                attachmentName = attachmentName?.take(120),
                attachmentMimeType = attachmentMimeType?.take(128)
            ) ?: return Result.failure(IllegalStateException("Unable to initialize encryption keys on this device"))

            val expiresAt = if (chat.disappearingSeconds > 0L) {
                System.currentTimeMillis() + chat.disappearingSeconds * 1000L
            } else null

            val clampedSize = attachmentSizeBytes.coerceIn(0L, 50_000_000L)
            val msgMap = mapOf(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "memberUids" to safeMembers,
                "text" to "",
                "encrypted" to true,
                "encryptionVersion" to envelope.encryptionVersion,
                "senderKeyId" to envelope.senderKeyId,
                "senderPublicKeyBase64" to envelope.senderPublicKeyBase64,
                "ciphertextBase64" to envelope.ciphertextBase64,
                "ivBase64" to envelope.ivBase64,
                "wrappedKeys" to envelope.wrappedKeys,
                "mediaCiphertextBase64" to envelope.mediaCiphertextBase64,
                "mediaIvBase64" to envelope.mediaIvBase64,
                "messageType" to safeMessageType,
                "replyToId" to replyTo?.id?.take(128),
                "mediaUrl" to mediaUrl?.take(1024),
                "attachmentSizeBytes" to if (clampedSize > 0L) clampedSize else null,
                "latitude" to latitude,
                "longitude" to longitude,
                "edited" to false,
                "deletedForEveryone" to false,
                "viewOnce" to viewOnce,
                "viewedByUids" to emptyList<String>(),
                "deliveredToUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "starredByUids" to emptyList<String>(),
                "reactionsList" to emptyList<String>(),
                "expiresAtEpochMs" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.document(msgPath).set(msgMap).await()

            val previewEnvelope = E2EECryptoManager.encryptPreviewV2(
                senderUid = uid,
                chatId = chat.id,
                messageId = msgId,
                recipientPublicKeysByUid = participantKeys,
                messageType = safeMessageType,
                text = cleanText.take(200),
                attachmentName = attachmentName?.take(120)
            )

            val chatUpdates = mutableMapOf<String, Any>(
                "lastMessageText" to "",
                "lastMessageId" to msgId,
                "lastMessageEncrypted" to (previewEnvelope != null),
                "lastMessageEncryptionVersion" to (previewEnvelope?.encryptionVersion ?: 2),
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to safeSenderName,
                "lastMessageType" to safeMessageType,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "lastMessageDeliveredToUids" to listOf(uid),
                "lastMessageReadByUids" to listOf(uid),
                "unreadByUids" to safeMembers.filter { it != uid },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (previewEnvelope != null) {
                chatUpdates["lastMessageSenderKeyId"] = previewEnvelope.senderKeyId
                chatUpdates["lastMessageCiphertextBase64"] = previewEnvelope.ciphertextBase64
                chatUpdates["lastMessageIvBase64"] = previewEnvelope.ivBase64
                chatUpdates["lastMessageWrappedKeys"] = previewEnvelope.wrappedKeys
            }
            db.collection("chats").document(chat.id).update(chatUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgPath)
            Result.failure(e)
        }
    }

    suspend fun markMessagesDelivered(
        chatId: String,
        messages: List<ChatMessage>,
        lastMessageId: String? = null,
        chatDeliveredToUids: List<String> = emptyList()
    ) {
        val uid = auth.currentUser?.uid ?: return
        val pending = messages.filter {
            it.id.isNotBlank() && it.senderId != uid && uid !in it.deliveredToUids
        }
        for (msg in pending.take(25)) {
            val updated = (msg.deliveredToUids + uid).distinct().take(50)
            runCatching {
                db.collection("chats").document(chatId)
                    .collection("messages").document(msg.id)
                    .update(
                        mapOf(
                            "deliveredToUids" to updated,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
        }
        val targetId = lastMessageId?.takeIf { it.isNotBlank() } ?: messages.lastOrNull()?.id
        val targetMsg = targetId?.let { id -> messages.firstOrNull { it.id == id } }
        val shouldUpdateChat = (targetMsg != null && targetMsg.senderId != uid && (targetMsg in pending || uid !in chatDeliveredToUids))
        if (shouldUpdateChat) {
            runCatching {
                db.collection("chats").document(chatId).update(
                    mapOf(
                        "lastMessageDeliveredToUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun markMessagesRead(
        chatId: String,
        messages: List<ChatMessage>,
        readReceiptsEnabled: Boolean,
        lastMessageId: String? = null,
        chatDeliveredToUids: List<String> = emptyList(),
        chatReadByUids: List<String> = emptyList()
    ) {
        val uid = auth.currentUser?.uid ?: return
        val needUpdate = messages.filter { msg ->
            msg.id.isNotBlank() && msg.senderId != uid &&
                (uid !in msg.deliveredToUids || (readReceiptsEnabled && uid !in msg.readByUids))
        }
        for (msg in needUpdate.take(30)) {
            val delivered = (msg.deliveredToUids + uid).distinct().take(50)
            val updates = mutableMapOf<String, Any>(
                "deliveredToUids" to delivered,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (readReceiptsEnabled && uid !in msg.readByUids) {
                updates["readByUids"] = (msg.readByUids + uid).distinct().take(50)
            }
            runCatching {
                db.collection("chats").document(chatId)
                    .collection("messages").document(msg.id)
                    .update(updates).await()
            }
        }
        val targetId = lastMessageId?.takeIf { it.isNotBlank() } ?: messages.lastOrNull()?.id
        val targetMsg = targetId?.let { id -> messages.firstOrNull { it.id == id } }
        if (targetMsg != null && targetMsg.senderId != uid) {
            val needsDelivered = uid !in chatDeliveredToUids
            val needsRead = readReceiptsEnabled && uid !in chatReadByUids
            if (targetMsg in needUpdate || needsDelivered || needsRead) {
                val chatPatch = mutableMapOf<String, Any>(
                    "lastMessageDeliveredToUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (readReceiptsEnabled) {
                    chatPatch["lastMessageReadByUids"] = FieldValue.arrayUnion(uid)
                }
                runCatching {
                    db.collection("chats").document(chatId).update(chatPatch).await()
                }
            }
        }
    }

    suspend fun markChatRead(chat: ChatThread): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid !in chat.unreadByUids) return Result.success(Unit)
        val path = "chats/${chat.id}"
        return try {
            db.document(path).update(
                mapOf(
                    "unreadByUids" to chat.unreadByUids.filter { it != uid },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertChatActivity(
        chat: ChatThread,
        typing: Boolean,
        recording: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (chat.id.isBlank()) return Result.success(Unit)
        val safeMembers = (chat.memberUids + uid).distinct().take(50)
        if (uid !in safeMembers) return Result.success(Unit)
        val path = "chats/${chat.id}/activity/$uid"
        val docRef = db.document(path)
        val nowMs = System.currentTimeMillis()
        val expiresAt = if (typing || recording) nowMs + ChatActivityResolver.ACTIVITY_TTL_MS else 0L
        return try {
            val patch = mapOf(
                "memberUids" to safeMembers,
                "typing" to typing,
                "recording" to recording,
                "lastActivityEpochMs" to nowMs,
                "expiresAtEpochMs" to expiresAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.update(patch).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    val createPayload = mapOf(
                        "chatId" to chat.id,
                        "userId" to uid,
                        "memberUids" to safeMembers,
                        "typing" to typing,
                        "recording" to recording,
                        "lastActivityEpochMs" to nowMs,
                        "expiresAtEpochMs" to expiresAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(createPayload).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatActivity(chatId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (chatId.isBlank()) return Result.success(Unit)
        val path = "chats/$chatId/activity/$uid"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun setTyping(chat: ChatThread, typing: Boolean): Result<Unit> {
        return upsertChatActivity(chat = chat, typing = typing, recording = false)
    }

    suspend fun forwardMessage(
        targetChat: ChatThread,
        senderName: String,
        original: ChatMessage,
        decodedText: String,
        decodedMediaBase64: String? = null,
        decodedAttachmentName: String? = null,
        decodedAttachmentMimeType: String? = null,
        peerPublicKeyBase64: String? = null,
        participantPublicKeysByUid: Map<String, List<String>> = emptyMap()
    ): Result<Unit> {
        return sendMessage(
            chat = targetChat,
            senderName = senderName,
            text = decodedText,
            messageType = original.messageType,
            peerPublicKeyBase64 = peerPublicKeyBase64,
            participantPublicKeysByUid = participantPublicKeysByUid,
            mediaBase64 = decodedMediaBase64 ?: original.mediaBase64,
            mediaUrl = original.mediaUrl,
            attachmentName = decodedAttachmentName ?: original.attachmentName,
            attachmentMimeType = decodedAttachmentMimeType ?: original.attachmentMimeType,
            attachmentSizeBytes = original.attachmentSizeBytes,
            latitude = original.latitude,
            longitude = original.longitude,
            viewOnce = false
        )
    }

    suspend fun pinChatMessage(chat: ChatThread, messageId: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid !in chat.adminUids) {
            return Result.failure(IllegalStateException("Only group admins can pin messages."))
        }
        val path = "chats/${chat.id}"
        return try {
            val updates = if (messageId.isNullOrBlank()) {
                mapOf(
                    "pinnedMessageId" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "pinnedMessageId" to messageId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChatFlag(chat: ChatThread, field: String, enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (chat.id.isBlank() || field !in VALID_TOGGLE_FIELDS) {
            return Result.failure(IllegalArgumentException("Invalid chat flag"))
        }
        val path = "chats/${chat.id}"
        val currentList = when (field) {
            "favoriteByUids" -> chat.favoriteByUids
            "pinnedByUids" -> chat.pinnedByUids
            "mutedByUids" -> chat.mutedByUids
            "archivedByUids" -> chat.archivedByUids
            else -> emptyList()
        }
        val updated = (if (enabled) (currentList + uid).distinct() else currentList.filter { it != uid }).take(50)
        return try {
            db.document(path).update(
                mapOf(field to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChatCategory(chatId: String, category: String): Result<Unit> {
        if (chatId.isBlank()) return Result.failure(IllegalArgumentException("Invalid conversation"))
        val safeCategory = if (category in VALID_CHAT_CATEGORIES) category else "PERSONAL"
        val path = "chats/$chatId"
        return try {
            db.document(path).update(
                mapOf("category" to safeCategory, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupSettings(
        chatId: String,
        title: String,
        description: String,
        disappearingSeconds: Long,
        onlyAdminsCanSend: Boolean
    ): Result<Unit> {
        if (chatId.isBlank()) return Result.failure(IllegalArgumentException("Invalid group"))
        val path = "chats/$chatId"
        return try {
            db.document(path).update(
                mapOf(
                    "title" to title.trim().ifBlank { "Group Chat" }.take(80),
                    "description" to description.trim().take(300),
                    "disappearingSeconds" to disappearingSeconds.coerceAtLeast(0L),
                    "onlyAdminsCanSend" to onlyAdminsCanSend,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addGroupMember(chat: ChatThread, newMemberUid: String): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val updated = (chat.memberUids + newMemberUid).distinct().take(50)
            db.document(path).update(
                mapOf("memberUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMessageReactions(
        uid: String,
        chatId: String,
        messageId: String
    ): Flow<List<MessageReactionRecord>> = flow {
        requireUserId()
        val path = "chats/$chatId/messages/$messageId/reactions"
        val query = db.collection("chats").document(chatId)
            .collection("messages").document(messageId)
            .collection("reactions")
            .whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(MessageReactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.reactedAtEpochMs }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleReaction(
        chatId: String,
        message: ChatMessage,
        emoji: String,
        userName: String = "ChatNova User",
        userPhotoBase64: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (chatId.isBlank() || message.id.isBlank() || emoji.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid reaction parameters"))
        }
        val path = "chats/$chatId/messages/${message.id}"
        val reactionPath = "$path/reactions/$uid"
        val safeEmoji = emoji.trim().take(32)
        val entry = "$uid:$safeEmoji"
        val removing = entry in message.reactionsList
        val updated = if (removing) {
            message.reactionsList.filter { it != entry }
        } else {
            (message.reactionsList.filterNot { it.startsWith("$uid:") } + entry).take(50)
        }
        return try {
            db.document(path).update(
                mapOf("reactionsList" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()

            val reactionRef = db.document(reactionPath)
            if (removing) {
                runCatching { reactionRef.delete().await() }
            } else {
                val safeName = userName.trim().ifBlank { "ChatNova User" }.take(60)
                val safeMembers = (message.memberUids + uid).filter { it.isNotBlank() }.distinct().take(50)
                val existingSnap = runCatching { reactionRef.get().await() }.getOrNull()
                if (existingSnap != null && existingSnap.exists()) {
                    val patch = mutableMapOf<String, Any>(
                        "emoji" to safeEmoji,
                        "userName" to safeName,
                        "reactedAtEpochMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!userPhotoBase64.isNullOrBlank()) {
                        patch["userPhotoBase64"] = userPhotoBase64.take(250000)
                    }
                    reactionRef.update(patch).await()
                } else {
                    val payload = mapOf(
                        "messageId" to message.id,
                        "chatId" to chatId,
                        "memberUids" to safeMembers,
                        "userId" to uid,
                        "userName" to safeName,
                        "userPhotoBase64" to userPhotoBase64?.take(250000),
                        "emoji" to safeEmoji,
                        "reactedAtEpochMs" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    reactionRef.set(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/$chatId/messages/${message.id}"
        val updated = if (uid in message.starredByUids) {
            message.starredByUids.filter { it != uid }
        } else {
            (message.starredByUids + uid).distinct().take(50)
        }
        return try {
            db.document(path).update(
                mapOf("starredByUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun batchStarMessages(chatId: String, messages: List<ChatMessage>, star: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            for (msg in messages) {
                val updated = if (star) {
                    (msg.starredByUids + uid).distinct().take(50)
                } else {
                    msg.starredByUids.filter { it != uid }
                }
                db.document("chats/$chatId/messages/${msg.id}").update(
                    mapOf("starredByUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    suspend fun markViewOnceOpened(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid in message.viewedByUids) return Result.success(Unit)
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            db.document(path).update(
                mapOf(
                    "viewedByUids" to (message.viewedByUids + uid).distinct().take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(
        chat: ChatThread,
        messageId: String,
        newText: String,
        participantPublicKeysByUid: Map<String, List<String>> = emptyMap()
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/${chat.id}/messages/$messageId"
        val cleanText = newText.trim().take(4000)
        return try {
            val participantKeys = resolveParticipantPublicKeys(
                memberUids = chat.memberUids,
                providedKeys = participantPublicKeysByUid,
                myUid = uid
            )
            val envelope = E2EECryptoManager.encryptEnvelopeV2(
                senderUid = uid,
                chatId = chat.id,
                messageId = messageId,
                recipientPublicKeysByUid = participantKeys,
                text = cleanText
            ) ?: return Result.failure(IllegalStateException("Unable to encrypt edited message"))

            db.document(path).update(
                mapOf(
                    "text" to "",
                    "encrypted" to true,
                    "encryptionVersion" to envelope.encryptionVersion,
                    "senderKeyId" to envelope.senderKeyId,
                    "senderPublicKeyBase64" to envelope.senderPublicKeyBase64,
                    "ciphertextBase64" to envelope.ciphertextBase64,
                    "ivBase64" to envelope.ivBase64,
                    "wrappedKeys" to envelope.wrappedKeys,
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (chat.lastMessageId == messageId) {
                val previewEnvelope = E2EECryptoManager.encryptPreviewV2(
                    senderUid = uid,
                    chatId = chat.id,
                    messageId = messageId,
                    recipientPublicKeysByUid = participantKeys,
                    messageType = "TEXT",
                    text = cleanText.take(200)
                )
                if (previewEnvelope != null) {
                    runCatching {
                        db.collection("chats").document(chat.id).update(
                            mapOf(
                                "lastMessageText" to "",
                                "lastMessageEncrypted" to true,
                                "lastMessageEncryptionVersion" to previewEnvelope.encryptionVersion,
                                "lastMessageSenderKeyId" to previewEnvelope.senderKeyId,
                                "lastMessageCiphertextBase64" to previewEnvelope.ciphertextBase64,
                                "lastMessageIvBase64" to previewEnvelope.ivBase64,
                                "lastMessageWrappedKeys" to previewEnvelope.wrappedKeys,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            db.document(path).update(
                mapOf(
                    "text" to "This message was deleted",
                    "encrypted" to false,
                    "deletedForEveryone" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                val chatRef = db.collection("chats").document(chatId)
                val chat = chatRef.get().await().toObject(ChatThread::class.java)
                if (chat != null && chat.lastMessageId == messageId) {
                    chatRef.update(
                        mapOf(
                            "lastMessageText" to "This message was deleted",
                            "lastMessageEncrypted" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createPoll(chat: ChatThread, senderName: String, question: String, options: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (chat.id.isBlank()) return Result.failure(IllegalArgumentException("Invalid conversation"))
        if (chat.chatType == "GROUP" && chat.onlyAdminsCanSend && uid !in chat.adminUids) {
            return Result.failure(IllegalStateException("Only group admins can create polls in this group"))
        }
        val cleanQuestion = question.trim().take(240)
        if (cleanQuestion.isEmpty()) return Result.failure(IllegalArgumentException("Poll question is required"))
        val pollId = "poll_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "chats/${chat.id}/polls/$pollId"
        val cleanOpts = options.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(10)
        if (cleanOpts.size < 2) return Result.failure(IllegalArgumentException("At least 2 options required"))
        val safeMembers = (chat.memberUids + uid).filter { it.isNotBlank() }.distinct().take(50)
        return try {
            db.document(path).set(
                mapOf(
                    "chatId" to chat.id,
                    "createdBy" to uid,
                    "memberUids" to safeMembers,
                    "question" to cleanQuestion,
                    "options" to cleanOpts,
                    "voteEntries" to emptyList<String>(),
                    "closed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendMessage(chat, senderName, "Poll: $cleanQuestion", messageType = "POLL")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun votePoll(chatId: String, poll: ChatPoll, optionIndex: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/$chatId/polls/${poll.id}"
        val updated = (poll.voteEntries.filterNot { it.startsWith("$uid:") } + "$uid:$optionIndex").take(200)
        return try {
            db.document(path).update(
                mapOf("voteEntries" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createEvent(
        chat: ChatThread,
        senderName: String,
        title: String,
        description: String,
        location: String,
        eventTimeEpochMs: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (chat.id.isBlank()) return Result.failure(IllegalArgumentException("Invalid conversation"))
        if (chat.chatType == "GROUP" && chat.onlyAdminsCanSend && uid !in chat.adminUids) {
            return Result.failure(IllegalStateException("Only group admins can create events in this group"))
        }
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Event title is required"))
        if (eventTimeEpochMs <= 0L) return Result.failure(IllegalArgumentException("Select a valid event date and time"))
        val eventId = "evt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "chats/${chat.id}/events/$eventId"
        val safeMembers = (chat.memberUids + uid).filter { it.isNotBlank() }.distinct().take(50)
        return try {
            db.document(path).set(
                mapOf(
                    "chatId" to chat.id,
                    "createdBy" to uid,
                    "memberUids" to safeMembers,
                    "title" to cleanTitle,
                    "description" to description.trim().take(400),
                    "location" to location.trim().take(160),
                    "eventTimeEpochMs" to eventTimeEpochMs,
                    "attendeeUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendMessage(chat, senderName, "Event: $cleanTitle", messageType = "EVENT")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleEventRsvp(chatId: String, event: ChatEvent): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/$chatId/events/${event.id}"
        val updated = if (uid in event.attendeeUids) {
            event.attendeeUids.filter { it != uid }
        } else {
            (event.attendeeUids + uid).distinct().take(50)
        }
        return try {
            db.document(path).update(
                mapOf("attendeeUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createCommunity(name: String, description: String, announcement: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Community name is required"))
        val id = "comm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "communities/$id"
        return try {
            db.document(path).set(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(400),
                    "ownerId" to uid,
                    "adminUids" to listOf(uid),
                    "memberUids" to listOf(uid),
                    "linkedChatIds" to emptyList<String>(),
                    "announcementText" to announcement.trim().take(500),
                    "discoverable" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinOrLeaveCommunity(community: Community): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "communities/${community.id}"
        val updated = if (uid in community.memberUids) {
            community.memberUids.filter { it != uid }
        } else {
            (community.memberUids + uid).distinct().take(50)
        }
        return try {
            db.document(path).update(
                mapOf("memberUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createStatus(
        authorName: String,
        statusType: String,
        caption: String,
        backgroundColorHex: String,
        mediaBase64: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val id = "st_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "statuses/$id"
        return try {
            val safeBg = backgroundColorHex.trim().let { if (it.length >= 4) it else "#080B0A" }.take(16)
            val safeType = if (statusType in listOf("TEXT", "IMAGE", "VIDEO", "VOICE")) statusType else "TEXT"
            val payload = mapOf(
                "userId" to uid,
                "authorName" to authorName.trim().ifBlank { "ChatNova User" }.take(60),
                "statusType" to safeType,
                "caption" to caption.trim().take(500),
                "backgroundColorHex" to safeBg,
                "mediaBase64" to mediaBase64?.take(350000),
                "visibility" to "CONTACTS_SCOPED",
                "allowedViewerUids" to emptyList<String>(),
                "excludedUids" to emptyList<String>(),
                "viewerUids" to emptyList<String>(),
                "reactionList" to emptyList<String>(),
                "expiresAtEpochMs" to (System.currentTimeMillis() + 86_400_000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid in status.viewerUids || status.userId == uid) return Result.success(Unit)
        val path = "statuses/${status.id}"
        return try {
            db.document(path).update(
                mapOf(
                    "viewerUids" to (status.viewerUids + uid).distinct().take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reactToStatus(status: StatusUpdate, emoji: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "statuses/${status.id}"
        return try {
            val updated = (status.reactionList.filterNot { it.startsWith("$uid:") } + "$uid:$emoji").take(50)
            db.document(path).update(
                mapOf("reactionList" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun scheduleMessage(chatId: String, chatTitle: String, text: String, scheduledAtEpochMs: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanText = text.trim().take(4000)
        if (chatId.isBlank() || cleanText.isEmpty() || scheduledAtEpochMs <= 0L) {
            return Result.failure(IllegalArgumentException("Enter a message and valid schedule time"))
        }
        val id = "sched_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "scheduled_messages/$id"
        return try {
            db.document(path).set(
                mapOf(
                    "userId" to uid,
                    "chatId" to chatId.take(128),
                    "chatTitle" to chatTitle.trim().ifBlank { "Chat" }.take(80),
                    "text" to cleanText,
                    "scheduledAtEpochMs" to scheduledAtEpochMs,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelScheduledMessage(schedId: String): Result<Unit> {
        val path = "scheduled_messages/$schedId"
        return try {
            db.document(path).update(
                mapOf("status" to "CANCELLED", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun dispatchScheduledMessageNow(
        sched: ScheduledMessage,
        chat: ChatThread,
        senderName: String
    ): Result<Unit> {
        val sendRes = sendMessage(chat, senderName, sched.text)
        if (sendRes.isFailure) return sendRes
        val path = "scheduled_messages/${sched.id}"
        return try {
            db.document(path).update(
                mapOf("status" to "SENT", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createNotification(
        title: String,
        body: String,
        category: String,
        relatedId: String? = null,
        targetUserId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeTitle = title.trim().ifBlank { "ChatNova" }.take(120)
        val safeBody = body.trim().ifBlank { "New update" }.take(400)
        val safeCategory = category.trim().ifBlank { "REMINDER" }.take(40)
        val recipientUid = targetUserId?.takeIf { it.isNotBlank() } ?: uid
        if (recipientUid != uid && safeCategory !in VALID_CROSS_USER_NOTIF_CATEGORIES) {
            return Result.failure(IllegalArgumentException("Unsupported cross-user notification category"))
        }
        val id = "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "notifications/$id"
        return try {
            val payload = mapOf(
                "userId" to recipientUid,
                "senderId" to uid,
                "title" to safeTitle,
                "body" to safeBody,
                "category" to safeCategory,
                "relatedId" to relatedId?.takeIf { it.isNotBlank() }?.take(128),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val path = "notifications/$notifId"
        return try {
            db.document(path).update(
                mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetId: String, targetType: String, reason: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanReason = reason.trim().take(500)
        if (targetId.isBlank() || targetType.isBlank() || cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("Please enter a reason (at least 3 characters)."))
        }
        val id = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "reports/$id"
        return try {
            db.document(path).set(
                mapOf(
                    "reporterId" to uid,
                    "targetId" to targetId.take(128),
                    "targetType" to targetType.take(40),
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
