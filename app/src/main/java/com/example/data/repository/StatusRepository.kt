package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.core.OperationType
import com.example.core.StatusMediaHelper
import com.example.core.handleFirestoreError
import com.example.data.model.ChatThread
import com.example.data.model.ContactRecord
import com.example.data.model.StatusDraftSlide
import com.example.data.model.StatusMediaChunk
import com.example.data.model.StatusUpdate
import com.example.data.model.StatusUploadProgress
import com.example.data.model.StatusViewerRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.util.UUID

class StatusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing statuses.")
    }

    fun observeStatuses(uid: String): Flow<List<StatusUpdate>> = flow {
        requireUserId()
        val ownFlow = db.collection("statuses")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap -> snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "statuses")
                throw error
            }

        val contactFlow = db.collection("statuses")
            .whereArrayContains("allowedViewerUids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, "statuses")
                throw error
            }

        emitAll(
            combine(ownFlow, contactFlow) { ownList, contactList ->
                val now = System.currentTimeMillis()
                (ownList + contactList)
                    .distinctBy { it.id }
                    .filter { it.expiresAtEpochMs > now }
                    .sortedWith(
                        compareBy<StatusUpdate> { it.slideOrder }
                            .thenBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    )
            }
        )
    }

    fun observeStatusViewers(authorUid: String, statusId: String): Flow<List<StatusViewerRecord>> = flow {
        requireUserId()
        val query = db.collection("statuses")
            .document(statusId)
            .collection("viewers")
            .whereEqualTo("authorId", authorUid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(StatusViewerRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.viewedAtEpochMs }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == authorUid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "statuses/$statusId/viewers")
                    }
                    throw error
                }
        )
    }

    fun computeAuthorizedAudience(
        settings: UserSettings,
        contacts: List<ContactRecord>
    ): Pair<List<String>, List<String>> {
        val eligibleContacts = contacts.filter { !it.blocked }.map { it.contactUid }.distinct()
        return when (settings.statusPrivacyMode) {
            "MY_CONTACTS_EXCEPT" -> {
                val excluded = settings.statusExcludedUids.distinct().take(500)
                val allowed = eligibleContacts.filterNot { it in excluded }.take(500)
                allowed to excluded
            }
            "ONLY_SHARE_WITH" -> {
                val allowed = settings.statusIncludedUids.filter { it in eligibleContacts }.distinct().take(500)
                allowed to emptyList()
            }
            else -> {
                eligibleContacts.take(500) to emptyList()
            }
        }
    }

    suspend fun publishStatusSlides(
        context: Context,
        slides: List<StatusDraftSlide>,
        myProfile: UserProfile,
        settings: UserSettings,
        contacts: List<ContactRecord>,
        onProgress: (StatusUploadProgress) -> Unit
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (slides.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one status slide."))
        val batchId = "batch_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val (allowedViewerUids, excludedUids) = computeAuthorizedAudience(settings, contacts)
        val expiresAt = System.currentTimeMillis() + 86_400_000L
        val safeAuthorName = myProfile.displayName.trim().ifBlank { "ChatNova User" }.take(60)

        return try {
            slides.forEachIndexed { index, slide ->
                val statusId = "st_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val path = "statuses/$statusId"
                onProgress(
                    StatusUploadProgress(
                        isUploading = true,
                        currentSlide = index + 1,
                        totalSlides = slides.size,
                        progress = (index.toFloat() / slides.size.toFloat()).coerceIn(0.05f, 0.95f),
                        statusLabel = "Sharing slide ${index + 1} of ${slides.size}..."
                    )
                )

                var mediaBase64: String? = when (slide.statusType) {
                    "IMAGE" -> slide.bitmapBase64
                    "VOICE" -> slide.voiceBase64
                    "VIDEO" -> slide.videoThumbnailBase64
                    else -> null
                }
                var mediaUrl: String? = null
                var storagePath: String? = null
                var mediaChunkCount = 0

                if (slide.statusType == "VIDEO" && slide.mediaUri != null) {
                    val videoBytes = StatusMediaHelper.readUriBytesCapped(context, slide.mediaUri, maxBytes = 3_500_000)
                        ?: return Result.failure(IllegalArgumentException("Video must be under 3.5 MB for instant status upload."))

                    val storageRefPath = "statuses/$uid/$statusId/video.mp4"
                    val storageUploaded = runCatching {
                        val ref = Firebase.storage.reference.child(storageRefPath)
                        ref.putBytes(videoBytes)
                            .addOnProgressListener { snap ->
                                val frac = if (snap.totalByteCount > 0) {
                                    snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()
                                } else 0.5f
                                onProgress(
                                    StatusUploadProgress(
                                        isUploading = true,
                                        currentSlide = index + 1,
                                        totalSlides = slides.size,
                                        progress = ((index + frac) / slides.size.toFloat()).coerceIn(0.05f, 0.98f),
                                        statusLabel = "Uploading video ${(frac * 100).toInt()}%..."
                                    )
                                )
                            }
                            .await()
                        val url = ref.downloadUrl.await().toString()
                        mediaUrl = url
                        storagePath = storageRefPath
                    }.isSuccess

                    if (!storageUploaded) {
                        // Automatic resilient fallback when Cloud Storage isn't initialized in Console:
                        // upload 210KB binary slices (<= 290KB base64) into /statuses/{statusId}/chunks/
                        val rawChunkSize = 210_000
                        val totalChunks = (videoBytes.size + rawChunkSize - 1) / rawChunkSize
                        for (chunkIdx in 0 until totalChunks) {
                            val start = chunkIdx * rawChunkSize
                            val end = minOf(videoBytes.size, start + rawChunkSize)
                            val chunkB64 = Base64.encodeToString(videoBytes, start, end - start, Base64.NO_WRAP)
                            val chunkId = "c_$chunkIdx"
                            db.collection("statuses").document(statusId)
                                .collection("chunks").document(chunkId)
                                .set(
                                    mapOf(
                                        "statusId" to statusId,
                                        "authorId" to uid,
                                        "allowedViewerUids" to allowedViewerUids,
                                        "chunkIndex" to chunkIdx,
                                        "dataBase64" to chunkB64,
                                        "createdAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            val frac = (chunkIdx + 1).toFloat() / totalChunks.toFloat()
                            onProgress(
                                StatusUploadProgress(
                                    isUploading = true,
                                    currentSlide = index + 1,
                                    totalSlides = slides.size,
                                    progress = ((index + frac) / slides.size.toFloat()).coerceIn(0.05f, 0.98f),
                                    statusLabel = "Syncing video segment ${chunkIdx + 1}/$totalChunks..."
                                )
                            )
                        }
                        mediaChunkCount = totalChunks
                    }
                }

                val safeBgHex = slide.backgroundColorHex.trim().let { if (it.length >= 4) it else "#080B0A" }.take(16)
                val safeBgEndHex = slide.backgroundColorEndHex?.trim()?.takeIf { it.length >= 4 }?.take(16)
                val safeTextHex = slide.textColorHex.trim().let { if (it.length >= 4) it else "#FFFFFF" }.take(16)
                val safeFontStyle = if (slide.fontStyle in listOf("MODERN", "CLASSIC", "MONO", "HANDWRITTEN", "SANS", "SERIF", "BOLD")) slide.fontStyle else "MODERN"
                val safeAlignment = if (slide.textAlignment in listOf("CENTER", "START", "END")) slide.textAlignment else "CENTER"
                val safeStatusType = if (slide.statusType in listOf("TEXT", "IMAGE", "VIDEO", "VOICE")) slide.statusType else "TEXT"

                val payload = mapOf(
                    "userId" to uid,
                    "authorName" to safeAuthorName,
                    "authorPhotoBase64" to myProfile.photoBase64?.take(250000),
                    "statusType" to safeStatusType,
                    "caption" to slide.caption.trim().take(700),
                    "backgroundColorHex" to safeBgHex,
                    "backgroundColorEndHex" to safeBgEndHex,
                    "textColorHex" to safeTextHex,
                    "fontStyle" to safeFontStyle,
                    "textAlignment" to safeAlignment,
                    "stickerTag" to slide.stickerTag?.take(24),
                    "mediaBase64" to mediaBase64?.take(350000),
                    "mediaUrl" to mediaUrl?.take(1024),
                    "storagePath" to storagePath?.take(256),
                    "mediaChunkCount" to mediaChunkCount,
                    "durationSeconds" to slide.durationSeconds.coerceIn(3, 90),
                    "batchId" to batchId,
                    "slideOrder" to index,
                    "visibility" to "CONTACTS_SCOPED",
                    "privacyMode" to settings.statusPrivacyMode,
                    "allowedViewerUids" to allowedViewerUids,
                    "excludedUids" to excludedUids,
                    "viewerUids" to emptyList<String>(),
                    "reactionList" to emptyList<String>(),
                    "expiresAtEpochMs" to expiresAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                db.document(path).set(payload).await()
            }

            onProgress(StatusUploadProgress(isUploading = false, currentSlide = slides.size, totalSlides = slides.size, progress = 1f))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses")
            Result.failure(e)
        }
    }

    suspend fun loadVideoPlayableUri(context: Context, status: StatusUpdate): Result<Uri> {
        if (!status.mediaUrl.isNullOrBlank()) {
            return Result.success(Uri.parse(status.mediaUrl))
        }
        if (status.mediaChunkCount <= 0) {
            return Result.failure(IllegalStateException("Video stream unavailable."))
        }
        return try {
            val uid = auth.currentUser?.uid
            val chunks = mutableListOf<StatusMediaChunk>()
            for (idx in 0 until status.mediaChunkCount) {
                val doc = db.collection("statuses").document(status.id)
                    .collection("chunks").document("c_$idx")
                    .get()
                    .await()
                val chunk = doc.toObject(StatusMediaChunk::class.java)
                if (chunk != null) chunks += chunk
            }
            if (chunks.isEmpty() && uid != null) {
                val querySnap = if (status.userId == uid) {
                    db.collection("statuses").document(status.id)
                        .collection("chunks").whereEqualTo("authorId", uid).get().await()
                } else {
                    db.collection("statuses").document(status.id)
                        .collection("chunks").whereArrayContains("allowedViewerUids", uid).get().await()
                }
                chunks += querySnap.toObjects(StatusMediaChunk::class.java)
            }
            val ordered = chunks.sortedBy { it.chunkIndex }
            if (ordered.isEmpty()) {
                return Result.failure(IllegalStateException("Video segments expired or missing."))
            }
            val baos = ByteArrayOutputStream()
            for (c in ordered) {
                baos.write(Base64.decode(c.dataBase64, Base64.NO_WRAP))
            }
            val uri = StatusMediaHelper.writeBytesToCacheVideo(context, status.id, baos.toByteArray())
            Result.success(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "statuses/${status.id}/chunks")
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(
        status: StatusUpdate,
        myProfile: UserProfile?,
        readReceiptsEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (status.userId == uid) return Result.success(Unit)
        if (!readReceiptsEnabled) return Result.success(Unit)
        if (uid !in status.allowedViewerUids || uid in status.excludedUids) return Result.success(Unit)

        return try {
            if (uid !in status.viewerUids) {
                db.collection("statuses").document(status.id).update(
                    mapOf(
                        "viewerUids" to (status.viewerUids + uid).distinct().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val viewerRef = db.collection("statuses").document(status.id)
                .collection("viewers").document(uid)
            val existing = viewerRef.get().await()
            val nowMs = System.currentTimeMillis()
            if (!existing.exists()) {
                val payload = mapOf(
                    "statusId" to status.id,
                    "authorId" to status.userId,
                    "viewerUid" to uid,
                    "viewerName" to (myProfile?.displayName ?: "ChatNova Contact").trim().ifBlank { "ChatNova Contact" }.take(60),
                    "viewerPhotoBase64" to myProfile?.photoBase64?.take(250000),
                    "viewedAtEpochMs" to nowMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                viewerRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "statuses/${status.id}")
            Result.failure(e)
        }
    }

    suspend fun reactAndNotifyStatus(
        status: StatusUpdate,
        emoji: String,
        myProfile: UserProfile,
        authorProfile: UserProfile?,
        msgRepo: MessagingRepository,
        authorMutedOrBlocked: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "statuses/${status.id}"
        return try {
            if ((uid in status.allowedViewerUids && uid !in status.excludedUids) || status.userId == uid) {
                val updated = (status.reactionList.filterNot { it.startsWith("$uid:") } + "$uid:$emoji").take(50)
                db.document(path).update(
                    mapOf("reactionList" to updated, "updatedAt" to FieldValue.serverTimestamp())
                ).await()

                val viewerRef = db.collection("statuses").document(status.id).collection("viewers").document(uid)
                if (viewerRef.get().await().exists()) {
                    runCatching {
                        viewerRef.update(
                            mapOf(
                                "reactionEmoji" to emoji.take(16),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            if (status.userId != uid) {
                val peer = authorProfile ?: UserProfile(userId = status.userId, displayName = status.authorName)
                val chatRes = msgRepo.getOrCreateDirectChat(myProfile, peer)
                val chatId = chatRes.getOrNull()
                if (chatId != null) {
                    val chatSnap = db.collection("chats").document(chatId).get().await()
                        .toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (chatSnap != null) {
                        val statusTag = "Status (${status.statusType.lowercase()}): ${status.caption.ifBlank { status.statusType }}"
                        msgRepo.sendMessage(
                            chat = chatSnap,
                            senderName = myProfile.displayName,
                            text = "Reacted $emoji to your status",
                            peerPublicKeyBase64 = peer.publicKeyBase64,
                            replyToPreviewOverride = statusTag
                        )
                    }
                }
                if (!authorMutedOrBlocked) {
                    msgRepo.createNotification(
                        title = "${myProfile.displayName} reacted $emoji to your status",
                        body = status.caption.ifBlank { "Tap to open conversation" },
                        category = "STATUS_REACTION",
                        relatedId = chatId,
                        targetUserId = status.userId
                    )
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

    suspend fun replyToStatus(
        status: StatusUpdate,
        replyText: String,
        myProfile: UserProfile,
        authorProfile: UserProfile?,
        msgRepo: MessagingRepository,
        authorMutedOrBlocked: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (status.userId == uid) return Result.failure(IllegalArgumentException("Cannot reply to your own status."))
        val cleanReply = replyText.trim()
        if (cleanReply.isEmpty()) return Result.failure(IllegalArgumentException("Reply cannot be empty."))

        val peer = authorProfile ?: UserProfile(userId = status.userId, displayName = status.authorName)
        val chatId = msgRepo.getOrCreateDirectChat(myProfile, peer).getOrElse { return Result.failure(it) }
        val chatSnap = db.collection("chats").document(chatId).get().await()
            .toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return Result.failure(IllegalStateException("Unable to load direct chat."))

        val statusPreview = "Status • ${status.caption.ifBlank { status.statusType }}"
        msgRepo.sendMessage(
            chat = chatSnap,
            senderName = myProfile.displayName,
            text = cleanReply,
            peerPublicKeyBase64 = peer.publicKeyBase64,
            replyToPreviewOverride = statusPreview
        ).getOrElse { return Result.failure(it) }

        if (!authorMutedOrBlocked) {
            msgRepo.createNotification(
                title = "${myProfile.displayName} replied to your status",
                body = cleanReply.take(200),
                category = "STATUS_REPLY",
                relatedId = chatId,
                targetUserId = status.userId
            )
        }
        return Result.success(chatId)
    }

    suspend fun deleteStatus(status: StatusUpdate): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (status.userId != uid) return Result.failure(IllegalStateException("Only the owner can delete this status."))
        return try {
            deleteSubcollectionDocs("statuses/${status.id}/viewers", uid)
            deleteSubcollectionDocs("statuses/${status.id}/chunks", uid)
            if (!status.storagePath.isNullOrBlank()) {
                runCatching { Firebase.storage.reference.child(status.storagePath).delete().await() }
            }
            db.collection("statuses").document(status.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "statuses/${status.id}")
            Result.failure(e)
        }
    }

    suspend fun cleanupExpiredOwnStatuses(uid: String) {
        if (auth.currentUser?.uid != uid) return
        val now = System.currentTimeMillis()
        runCatching {
            val snap = db.collection("statuses")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            val own = snap.toObjects(StatusUpdate::class.java)
            for (st in own) {
                if (st.expiresAtEpochMs <= now) {
                    deleteStatus(st)
                }
            }
        }
    }

    suspend fun syncActiveStatusesPrivacy(
        uid: String,
        settings: UserSettings,
        contacts: List<ContactRecord>
    ) {
        if (auth.currentUser?.uid != uid) return
        val (allowed, excluded) = computeAuthorizedAudience(settings, contacts)
        runCatching {
            val snap = db.collection("statuses")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            for (doc in snap.documents) {
                doc.reference.update(
                    mapOf(
                        "privacyMode" to settings.statusPrivacyMode,
                        "allowedViewerUids" to allowed,
                        "excludedUids" to excluded,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    private suspend fun deleteSubcollectionDocs(collectionPath: String, authorUid: String) {
        runCatching {
            val snap = db.collection(collectionPath)
                .whereEqualTo("authorId", authorUid)
                .get()
                .await()
            for (d in snap.documents) {
                d.reference.delete().await()
            }
        }
    }
}
