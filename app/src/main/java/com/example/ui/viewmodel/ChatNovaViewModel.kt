package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.AppPreferences
import com.example.core.ChatActivityResolver
import com.example.core.E2EECryptoManager
import com.example.core.HeaderPresenceStatus
import com.example.core.PhoneContactsHelper
import com.example.data.model.CallSession
import com.example.data.model.ChatActivityStatus
import com.example.data.model.ChatEvent
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPoll
import com.example.data.model.ChatThread
import com.example.data.model.Community
import com.example.data.model.ContactRecord
import com.example.data.model.ContactSyncResult
import com.example.data.model.DeviceSession
import com.example.data.model.EmojiEntry
import com.example.data.model.EmojiGifUserPrefs
import com.example.data.model.GifItem
import com.example.data.model.MessageReactionRecord
import com.example.data.model.NotificationItem
import com.example.data.model.PrivateAccount
import com.example.data.model.ScheduledMessage
import com.example.data.model.StatusDraftSlide
import com.example.data.model.StatusUpdate
import com.example.data.model.StatusUploadProgress
import com.example.data.model.StatusViewerRecord
import com.example.data.model.StickerItem
import com.example.data.model.StickerPack
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.model.VaultItem
import com.example.data.repository.AuthAndProfileRepository
import com.example.data.repository.EmojiGifStickerRepository
import com.example.data.repository.GifFeedResult
import com.example.data.repository.MessagingRepository
import com.example.data.repository.StatusRepository
import com.example.data.repository.WebRtcCallManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AuthorStatusGroup(
    val authorUid: String,
    val authorName: String,
    val authorPhotoBase64: String?,
    val avatarHue: Long,
    val statuses: List<StatusUpdate>,
    val latestEpochMs: Long,
    val hasUnseen: Boolean,
    val isMuted: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatNovaViewModel(
    val currentUserId: String,
    private val authDisplayName: String,
    private val authEmail: String?,
    private val authRepo: AuthAndProfileRepository,
    private val msgRepo: MessagingRepository,
    private val statusRepo: StatusRepository,
    private val emojiRepo: EmojiGifStickerRepository,
    val prefs: AppPreferences,
    val callManager: WebRtcCallManager
) : ViewModel() {

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _contactSyncResult = MutableStateFlow<ContactSyncResult?>(null)
    val contactSyncResult: StateFlow<ContactSyncResult?> = _contactSyncResult.asStateFlow()

    private val _isSyncingContacts = MutableStateFlow(false)
    val isSyncingContacts: StateFlow<Boolean> = _isSyncingContacts.asStateFlow()

    private val _statusUploadProgress = MutableStateFlow(StatusUploadProgress())
    val statusUploadProgress: StateFlow<StatusUploadProgress> = _statusUploadProgress.asStateFlow()

    private val _unicodeEmojis = MutableStateFlow<List<EmojiEntry>>(emptyList())
    val unicodeEmojis: StateFlow<List<EmojiEntry>> = _unicodeEmojis.asStateFlow()

    private val _gifItems = MutableStateFlow<List<GifItem>>(emptyList())
    val gifItems: StateFlow<List<GifItem>> = _gifItems.asStateFlow()

    private val _gifLoading = MutableStateFlow(false)
    val gifLoading: StateFlow<Boolean> = _gifLoading.asStateFlow()

    private val _gifConfigRequired = MutableStateFlow(false)
    val gifConfigRequired: StateFlow<Boolean> = _gifConfigRequired.asStateFlow()

    private val _gifError = MutableStateFlow<String?>(null)
    val gifError: StateFlow<String?> = _gifError.asStateFlow()

    private val _mediaSendProgress = MutableStateFlow<Float?>(null)
    val mediaSendProgress: StateFlow<Float?> = _mediaSendProgress.asStateFlow()

    private val _keyRingRevision = MutableStateFlow(0)
    val keyRingRevision: StateFlow<Int> = _keyRingRevision.asStateFlow()

    private val _extraProfiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())

    private val _isNetworkOnline = MutableStateFlow(checkCurrentNetworkOnline(prefs.appContext))
    val isNetworkOnline: StateFlow<Boolean> = _isNetworkOnline.asStateFlow()

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var typingDebounceJob: Job? = null
    private var typingIdleTimeoutJob: Job? = null
    private var activityHeartbeatJob: Job? = null
    private var activeTrackedChat: ChatThread? = null
    private var localTypingActive: Boolean = false
    private var localRecordingActive: Boolean = false
    private var lastActivityPushEpochMs: Long = 0L

    private var lastFailedStatusSlides: List<StatusDraftSlide> = emptyList()

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Stream error ($label)", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val myProfile: StateFlow<UserProfile?> = authRepo.observeMyProfile(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            Log.w(TAG, "Profile error", fsErr ?: err)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val privateAccount: StateFlow<PrivateAccount?> = authRepo.observePrivateAccount(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val settings: StateFlow<UserSettings> = authRepo.observeSettings(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(UserSettings(userId = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings(userId = currentUserId))

    val discoverableUsers: StateFlow<UiState<List<UserProfile>>> =
        authRepo.observeDiscoverableUsers(currentUserId).toUiState("users")

    val contacts: StateFlow<List<ContactRecord>> = authRepo.observeContacts(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val devices: StateFlow<List<DeviceSession>> = authRepo.observeDevices(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vaultItems: StateFlow<List<VaultItem>> = authRepo.observeVaultItems(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        msgRepo.observeChats(currentUserId).toUiState("chats")

    val cachedChatPreviews: StateFlow<Map<String, String>> = prefs.observeCachedChatPreviews(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val participantProfiles: StateFlow<Map<String, UserProfile>> = combine(
        discoverableUsers,
        myProfile,
        _extraProfiles
    ) { usersState, me, extra ->
        val map = LinkedHashMap<String, UserProfile>()
        map.putAll(extra)
        (usersState as? UiState.Success)?.data?.forEach { map[it.userId] = it }
        if (me != null) map[me.userId] = me
        map
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val emojiPrefs: StateFlow<EmojiGifUserPrefs> = emojiRepo.observeUserPrefs(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(EmojiGifUserPrefs(userId = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), EmojiGifUserPrefs(userId = currentUserId))

    val customStickerPacks: StateFlow<List<StickerPack>> = emojiRepo.observeCustomStickerPacks(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allStickerPacks: StateFlow<List<StickerPack>> = customStickerPacks
        .map { custom -> EmojiGifStickerRepository.BUILT_IN_STICKER_PACKS + custom }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), EmojiGifStickerRepository.BUILT_IN_STICKER_PACKS)

    val recentGifs: StateFlow<List<GifItem>> = emojiPrefs
        .map { emojiRepo.parseRecentGifs(it.recentGifsJson) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val communitiesState: StateFlow<UiState<List<Community>>> =
        msgRepo.observeCommunities(currentUserId).toUiState("communities")

    val locallySeenStatusIds: StateFlow<Set<String>> = prefs.observeLocallySeenStatusIds(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val rawStatusesState: StateFlow<UiState<List<StatusUpdate>>> =
        statusRepo.observeStatuses(currentUserId).toUiState("statuses")

    /**
     * Strictly authorized contact-only & non-expired status list.
     * Never shows statuses from unknown/non-contact users or blocked contacts.
     */
    val statusesState: StateFlow<UiState<List<StatusUpdate>>> = combine(
        rawStatusesState,
        contacts
    ) { rawState, myContacts ->
        when (rawState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> rawState
            is UiState.Success -> {
                val allowedContactUids = myContacts.filter { !it.blocked }.map { it.contactUid }.toSet()
                val blockedUids = myContacts.filter { it.blocked }.map { it.contactUid }.toSet()
                val now = System.currentTimeMillis()
                val filtered = rawState.data.filter { status ->
                    val notExpired = status.expiresAtEpochMs > now
                    val notBlocked = status.userId !in blockedUids
                    val isOwn = status.userId == currentUserId
                    val isAuthorizedContact = status.userId in allowedContactUids &&
                        currentUserId in status.allowedViewerUids &&
                        currentUserId !in status.excludedUids
                    notExpired && notBlocked && (isOwn || isAuthorizedContact)
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val statusAuthorGroups: StateFlow<List<AuthorStatusGroup>> = combine(
        statusesState,
        contacts,
        discoverableUsers,
        settings,
        locallySeenStatusIds
    ) { stState, myContacts, usersState, userSettings, localSeen ->
        val list = (stState as? UiState.Success)?.data ?: return@combine emptyList()
        val users = (usersState as? UiState.Success)?.data ?: emptyList()
        val mutedSet = userSettings.mutedStatusAuthorUids.toSet()

        list.filter { it.userId != currentUserId }
            .groupBy { it.userId }
            .map { (authorUid, authorStatuses) ->
                val sortedSlides = authorStatuses.sortedWith(
                    compareBy<StatusUpdate> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        .thenBy { it.slideOrder }
                )
                val profile = users.firstOrNull { it.userId == authorUid }
                val contact = myContacts.firstOrNull { it.contactUid == authorUid }
                val displayName = contact?.displayName?.takeIf { it.isNotBlank() }
                    ?: profile?.displayName?.takeIf { it.isNotBlank() }
                    ?: sortedSlides.lastOrNull()?.authorName
                    ?: "Contact"
                val photo = profile?.photoBase64 ?: sortedSlides.lastOrNull()?.authorPhotoBase64
                val latestMs = sortedSlides.maxOfOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: 0L
                val hasUnseen = sortedSlides.any { st ->
                    currentUserId !in st.viewerUids && st.id !in localSeen
                }
                val isMuted = (authorUid in mutedSet) || (contact?.muted == true)
                AuthorStatusGroup(
                    authorUid = authorUid,
                    authorName = displayName,
                    authorPhotoBase64 = photo,
                    avatarHue = profile?.avatarHue ?: ((displayName.hashCode() and 0x7fffffff) % 360).toLong(),
                    statuses = sortedSlides,
                    latestEpochMs = latestMs,
                    hasUnseen = hasUnseen,
                    isMuted = isMuted
                )
            }
            .sortedByDescending { it.latestEpochMs }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val callsState: StateFlow<UiState<List<CallSession>>> =
        msgRepo.observeCalls(currentUserId).toUiState("calls")

    val scheduledMessages: StateFlow<List<ScheduledMessage>> = msgRepo.observeScheduledMessages(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<NotificationItem>> = msgRepo.observeNotifications(currentUserId)
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeMessages: StateFlow<UiState<List<ChatMessage>>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(emptyList())
            else msgRepo.observeMessages(currentUserId, chatId)
        }
        .toUiState("messages")

    val activePolls: StateFlow<List<ChatPoll>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(emptyList())
            else msgRepo.observePolls(currentUserId, chatId)
        }
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeEvents: StateFlow<List<ChatEvent>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(emptyList())
            else msgRepo.observeEvents(currentUserId, chatId)
        }
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeChatActivity: StateFlow<List<ChatActivityStatus>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(emptyList())
            else msgRepo.observeChatActivity(currentUserId, chatId)
        }
        .catch { err ->
            val fsErr = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && err is CancellationException) throw err
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activityClockTickMs: StateFlow<Long> = activeChatActivity
        .flatMapLatest { list ->
            val hasPeerActivity = list.any {
                it.userId != currentUserId && (it.typing || it.recording)
            }
            if (!hasPeerActivity) {
                flowOf(System.currentTimeMillis())
            } else {
                flow {
                    while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                        emit(System.currentTimeMillis())
                        delay(1000L)
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), System.currentTimeMillis())

    val hasPin: StateFlow<Boolean> = prefs.observeHasPin(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val biometricEnabled: StateFlow<Boolean> = prefs.observeBiometricEnabled(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val lockedChatIds: StateFlow<Set<String>> = prefs.observeLockedChatIds(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    init {
        viewModelScope.launch {
            E2EECryptoManager.loadUserKeys(currentUserId, prefs)
            _keyRingRevision.value = _keyRingRevision.value + 1
            val res = authRepo.ensureUserInitialized(authDisplayName, authEmail, prefs)
            _keyRingRevision.value = _keyRingRevision.value + 1
            if (res.isFailure) {
                _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Account sync failed."
            } else {
                statusRepo.cleanupExpiredOwnStatuses(currentUserId)
            }
        }
        viewModelScope.launch {
            _unicodeEmojis.value = emojiRepo.loadAllUnicodeEmojis()
        }
        // Hydrate participant profiles (including non-discoverable peers) and cache decrypted chat previews
        viewModelScope.launch {
            combine(chatsState, _keyRingRevision) { st, _ -> st }.collect { st ->
                val list = (st as? UiState.Success)?.data ?: return@collect
                val knownIds = participantProfiles.value.keys
                val missingIds = list.flatMap { it.memberUids }
                    .distinct()
                    .filter { it != currentUserId && it !in knownIds }
                if (missingIds.isNotEmpty()) {
                    val fetched = authRepo.fetchProfilesByIds(missingIds)
                    if (fetched.isNotEmpty()) {
                        _extraProfiles.value = _extraProfiles.value + fetched
                    }
                }
                for (chat in list) {
                    if (chat.lastMessageEncrypted &&
                        !chat.lastMessageCiphertextBase64.isNullOrBlank() &&
                        !chat.lastMessageIvBase64.isNullOrBlank()
                    ) {
                        val out = E2EECryptoManager.decryptPreviewV2(
                            myUid = currentUserId,
                            chatId = chat.id,
                            messageId = chat.lastMessageId ?: chat.id,
                            senderId = chat.lastMessageSenderId.orEmpty(),
                            ciphertextBase64 = chat.lastMessageCiphertextBase64,
                            ivBase64 = chat.lastMessageIvBase64,
                            wrappedKeys = chat.lastMessageWrappedKeys
                        )
                        if (out is E2EECryptoManager.DecryptionOutcome.Success) {
                            val type = out.messageTypeHint ?: chat.lastMessageType
                            val formatted = formatPreviewByType(type, out.text, out.attachmentName)
                            if (formatted.isNotBlank()) {
                                prefs.saveCachedChatPreview(currentUserId, chat.id, formatted)
                            }
                        }
                    }
                }
            }
        }
        // Background WhatsApp-style delivery ack when unread/undelivered chats arrive while user is online
        viewModelScope.launch {
            combine(chatsState, isNetworkOnline) { st, online -> st to online }
                .collect { (st, online) ->
                    if (!online) return@collect
                    val list = (st as? UiState.Success)?.data ?: return@collect
                    val pendingDeliveryChats = list.filter { chat ->
                        currentUserId in chat.unreadByUids ||
                            (chat.lastMessageSenderId != null &&
                                chat.lastMessageSenderId != currentUserId &&
                                currentUserId !in chat.lastMessageDeliveredToUids)
                    }
                    for (chat in pendingDeliveryChats.take(8)) {
                        runCatching {
                            val msgs = msgRepo.observeMessages(currentUserId, chat.id).firstOrNull().orEmpty()
                            msgRepo.markMessagesDelivered(
                                chatId = chat.id,
                                messages = msgs,
                                lastMessageId = chat.lastMessageId,
                                chatDeliveredToUids = chat.lastMessageDeliveredToUids
                            )
                        }
                    }
                }
        }
        // Monitor device network connectivity to halt/clear ephemeral indicators cleanly offline
        registerNetworkMonitor()
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun openChat(chatId: String) {
        val previous = _activeChatId.value
        if (previous != null && previous != chatId) {
            clearOwnChatActivity(previous)
        }
        _activeChatId.value = chatId
        val currentChats = (chatsState.value as? UiState.Success)?.data ?: return
        val chat = currentChats.firstOrNull { it.id == chatId } ?: return
        viewModelScope.launch { msgRepo.markChatRead(chat) }
    }

    fun closeChat() {
        val closingChatId = _activeChatId.value
        clearOwnChatActivity(closingChatId)
        _activeChatId.value = null
    }

    fun onAppBackgrounded() {
        clearOwnChatActivity(_activeChatId.value)
    }

    private fun buildParticipantPublicKeysMap(chat: ChatThread): Map<String, List<String>> {
        val profiles = participantProfiles.value
        val result = LinkedHashMap<String, List<String>>()
        for (memberUid in (chat.memberUids + currentUserId).distinct()) {
            val profile = profiles[memberUid]
            val keys = buildList {
                profile?.devicePublicKeys?.values?.forEach { if (it.isNotBlank()) add(it) }
                profile?.publicKeyBase64?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (memberUid == currentUserId) {
                    E2EECryptoManager.getAllLocalKeyInfos(currentUserId).forEach { add(it.publicKeyBase64) }
                }
            }.distinct()
            if (keys.isNotEmpty()) result[memberUid] = keys
        }
        return result
    }

    fun resolveMessageDecryption(chat: ChatThread, message: ChatMessage): E2EECryptoManager.DecryptionOutcome {
        if (message.deletedForEveryone) {
            return E2EECryptoManager.DecryptionOutcome.Success(text = "This message was deleted")
        }
        if (!message.encrypted || message.ciphertextBase64.isNullOrBlank() || message.ivBase64.isNullOrBlank()) {
            return E2EECryptoManager.DecryptionOutcome.Success(
                text = message.text,
                replyToPreview = message.replyToPreview,
                mediaBase64 = message.mediaBase64,
                attachmentName = message.attachmentName,
                attachmentMimeType = message.attachmentMimeType
            )
        }
        if (message.encryptionVersion >= 2 || message.wrappedKeys.isNotEmpty()) {
            return E2EECryptoManager.decryptEnvelopeV2(
                myUid = currentUserId,
                chatId = chat.id,
                messageId = message.id,
                senderId = message.senderId,
                ciphertextBase64 = message.ciphertextBase64,
                ivBase64 = message.ivBase64,
                wrappedKeys = message.wrappedKeys,
                mediaCiphertextBase64 = message.mediaCiphertextBase64,
                mediaIvBase64 = message.mediaIvBase64
            )
        }
        // Legacy v1 message decryption with candidate historical keys
        val profiles = participantProfiles.value
        val candidateKeys = buildList {
            message.senderPublicKeyBase64?.takeIf { it.isNotBlank() }?.let { add(it) }
            chat.memberUids.filter { it != currentUserId }.forEach { peerUid ->
                val p = profiles[peerUid]
                p?.devicePublicKeys?.values?.forEach { if (it.isNotBlank()) add(it) }
                p?.publicKeyBase64?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }.distinct()
        if (candidateKeys.isEmpty()) {
            return E2EECryptoManager.DecryptionOutcome.Error(
                E2EECryptoManager.DecryptionErrorReason.PEER_KEY_MISSING,
                "Contact encryption key unavailable — tap Retry"
            )
        }
        val legacyText = E2EECryptoManager.decryptMessageV1WithCandidates(
            myUid = currentUserId,
            candidatePublicKeys = candidateKeys,
            chatId = chat.id,
            ciphertextBase64 = message.ciphertextBase64,
            ivBase64 = message.ivBase64
        )
        return if (legacyText != null) {
            E2EECryptoManager.DecryptionOutcome.Success(
                text = legacyText,
                replyToPreview = message.replyToPreview,
                mediaBase64 = message.mediaBase64,
                attachmentName = message.attachmentName,
                attachmentMimeType = message.attachmentMimeType
            )
        } else {
            E2EECryptoManager.DecryptionOutcome.Error(
                E2EECryptoManager.DecryptionErrorReason.KEY_NOT_ON_DEVICE,
                "Message key unavailable on this device — sync keys or tap Retry"
            )
        }
    }

    fun decryptIfNeeded(chat: ChatThread, message: ChatMessage): String {
        return when (val out = resolveMessageDecryption(chat, message)) {
            is E2EECryptoManager.DecryptionOutcome.Success -> out.text
            is E2EECryptoManager.DecryptionOutcome.Error -> out.message
        }
    }

    fun resolveChatPreview(chat: ChatThread): String {
        if (chat.lastMessageEncrypted &&
            !chat.lastMessageCiphertextBase64.isNullOrBlank() &&
            !chat.lastMessageIvBase64.isNullOrBlank()
        ) {
            val outcome = E2EECryptoManager.decryptPreviewV2(
                myUid = currentUserId,
                chatId = chat.id,
                messageId = chat.lastMessageId ?: chat.id,
                senderId = chat.lastMessageSenderId.orEmpty(),
                ciphertextBase64 = chat.lastMessageCiphertextBase64,
                ivBase64 = chat.lastMessageIvBase64,
                wrappedKeys = chat.lastMessageWrappedKeys
            )
            if (outcome is E2EECryptoManager.DecryptionOutcome.Success) {
                val type = outcome.messageTypeHint ?: chat.lastMessageType
                val formatted = formatPreviewByType(type, outcome.text, outcome.attachmentName)
                if (formatted.isNotBlank()) return formatted
            }
        }
        val cached = cachedChatPreviews.value[chat.id]
        if (!cached.isNullOrBlank() && cached != LEGACY_ENCRYPTED_PLACEHOLDER) {
            return cached
        }
        val raw = chat.lastMessageText.trim()
        if (raw.isNotBlank() && raw != LEGACY_ENCRYPTED_PLACEHOLDER) {
            return formatPreviewByType(chat.lastMessageType, raw)
        }
        return formatPreviewFallback(chat.lastMessageType)
    }

    fun formatPreviewByType(
        messageType: String,
        decodedText: String,
        attachmentName: String? = null
    ): String {
        return when (messageType) {
            "VOICE_NOTE" -> "🎤 Voice message"
            "IMAGE" -> "📷 Photo"
            "VIDEO" -> "🎥 Video"
            "DOCUMENT" -> "📄 Document"
            "STICKER", "AI_STICKER" -> "✨ Sticker"
            "GIF" -> "🖼️ GIF"
            "LOCATION" -> "📍 Location"
            "POLL" -> decodedText.ifBlank { "📊 Poll" }
            "EVENT" -> decodedText.ifBlank { "📅 Event" }
            else -> decodedText.ifBlank { attachmentName.orEmpty() }
        }
    }

    private fun formatPreviewFallback(messageType: String): String {
        return when (messageType) {
            "VOICE_NOTE" -> "🎤 Voice message"
            "IMAGE" -> "📷 Photo"
            "VIDEO" -> "🎥 Video"
            "DOCUMENT" -> "📄 Document"
            "STICKER", "AI_STICKER" -> "✨ Sticker"
            "GIF" -> "🖼️ GIF"
            "LOCATION" -> "📍 Location"
            "POLL" -> "📊 Poll"
            "EVENT" -> "📅 Event"
            else -> ""
        }
    }

    fun retryDecryption() {
        viewModelScope.launch {
            E2EECryptoManager.loadUserKeys(currentUserId, prefs)
            val currentChats = (chatsState.value as? UiState.Success)?.data.orEmpty()
            val memberIds = currentChats.flatMap { it.memberUids }.distinct().filter { it != currentUserId }
            if (memberIds.isNotEmpty()) {
                val fetched = authRepo.fetchProfilesByIds(memberIds)
                if (fetched.isNotEmpty()) {
                    _extraProfiles.value = _extraProfiles.value + fetched
                }
            }
            authRepo.ensureUserInitialized(authDisplayName, authEmail, prefs)
            _keyRingRevision.value = _keyRingRevision.value + 1
        }
    }

    fun backupEncryptionKeys(passphrase: String, onDone: (Result<Int>) -> Unit = {}) {
        viewModelScope.launch {
            val res = authRepo.uploadEncryptedKeyBackup(passphrase)
            res.onSuccess { count ->
                _bannerMessage.value = "Backed up $count encryption key(s) securely"
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to save key backup"
            }
            onDone(res)
        }
    }

    fun restoreEncryptionKeys(passphrase: String, onDone: (Result<Int>) -> Unit = {}) {
        viewModelScope.launch {
            val res = authRepo.restoreEncryptedKeyBackup(passphrase, prefs)
            res.onSuccess { count ->
                _keyRingRevision.value = _keyRingRevision.value + 1
                _bannerMessage.value = if (count > 0) {
                    "Restored $count encryption key(s)"
                } else {
                    "Encryption keys are already synced on this device"
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Failed to restore key backup"
            }
            onDone(res)
        }
    }

    fun startDirectChat(peer: UserProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            val me = myProfile.value ?: UserProfile(userId = currentUserId, displayName = authDisplayName)
            authRepo.saveContact(peer)
            val res = msgRepo.getOrCreateDirectChat(me, peer)
            res.onSuccess { chatId -> onOpened(chatId) }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Unable to start conversation" }
        }
    }

    fun createGroup(title: String, description: String, memberUids: List<String>, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val name = myProfile.value?.displayName ?: authDisplayName
            val res = msgRepo.createGroupChat(title, description, memberUids, name)
            res.onSuccess { onCreated(it) }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to create group" }
        }
    }

    fun sendMessage(
        chat: ChatThread,
        text: String,
        messageType: String = "TEXT",
        replyTo: ChatMessage? = null,
        mediaBase64: String? = null,
        mediaUrl: String? = null,
        attachmentName: String? = null,
        attachmentMimeType: String? = null,
        attachmentSizeBytes: Long = 0L,
        latitude: Double? = null,
        longitude: Double? = null,
        viewOnce: Boolean = false
    ) {
        clearOwnChatActivity(chat.id)
        viewModelScope.launch {
            val senderName = myProfile.value?.displayName ?: authDisplayName
            val participantKeys = buildParticipantPublicKeysMap(chat)
            val replyPreview = replyTo?.let { decryptIfNeeded(chat, it).take(140) }
            val res = msgRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                text = text,
                messageType = messageType,
                participantPublicKeysByUid = participantKeys,
                replyTo = replyTo,
                mediaBase64 = mediaBase64,
                mediaUrl = mediaUrl,
                attachmentName = attachmentName,
                attachmentMimeType = attachmentMimeType,
                attachmentSizeBytes = attachmentSizeBytes,
                latitude = latitude,
                longitude = longitude,
                viewOnce = viewOnce,
                replyToPreviewOverride = replyPreview
            )
            res.onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun sendDocumentMessage(
        chat: ChatThread,
        docName: String,
        mimeType: String,
        sizeBytes: Long,
        base64: String?,
        replyTo: ChatMessage? = null
    ) {
        clearOwnChatActivity(chat.id)
        viewModelScope.launch {
            _mediaSendProgress.value = 0.2f
            delay(80L)
            _mediaSendProgress.value = 0.55f
            val senderName = myProfile.value?.displayName ?: authDisplayName
            val participantKeys = buildParticipantPublicKeysMap(chat)
            val replyPreview = replyTo?.let { decryptIfNeeded(chat, it).take(140) }
            val res = msgRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                text = docName,
                messageType = "DOCUMENT",
                participantPublicKeysByUid = participantKeys,
                replyTo = replyTo,
                mediaBase64 = base64,
                attachmentName = docName,
                attachmentMimeType = mimeType,
                attachmentSizeBytes = sizeBytes,
                replyToPreviewOverride = replyPreview
            )
            _mediaSendProgress.value = 1f
            delay(120L)
            _mediaSendProgress.value = null
            res.onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to send document" }
        }
    }

    fun sendGifMessage(chat: ChatThread, gif: GifItem, replyTo: ChatMessage? = null) {
        clearOwnChatActivity(chat.id)
        viewModelScope.launch {
            _mediaSendProgress.value = 0.25f
            emojiRepo.recordGifUsed(emojiPrefs.value, gif)
            _mediaSendProgress.value = 0.65f
            val senderName = myProfile.value?.displayName ?: authDisplayName
            val participantKeys = buildParticipantPublicKeysMap(chat)
            val replyPreview = replyTo?.let { decryptIfNeeded(chat, it).take(140) }
            val res = msgRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                text = gif.title.ifBlank { "GIF" },
                messageType = "GIF",
                participantPublicKeysByUid = participantKeys,
                replyTo = replyTo,
                mediaUrl = gif.gifUrl,
                attachmentName = "${gif.title.ifBlank { "gif" }.take(32)}.gif",
                attachmentMimeType = "image/gif",
                replyToPreviewOverride = replyPreview
            )
            _mediaSendProgress.value = 1f
            delay(120L)
            _mediaSendProgress.value = null
            res.onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to send GIF" }
        }
    }

    fun sendUploadedGifBase64(chat: ChatThread, fileName: String, base64: String, replyTo: ChatMessage? = null) {
        clearOwnChatActivity(chat.id)
        viewModelScope.launch {
            _mediaSendProgress.value = 0.35f
            val senderName = myProfile.value?.displayName ?: authDisplayName
            val participantKeys = buildParticipantPublicKeysMap(chat)
            val replyPreview = replyTo?.let { decryptIfNeeded(chat, it).take(140) }
            val res = msgRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                text = fileName,
                messageType = "GIF",
                participantPublicKeysByUid = participantKeys,
                replyTo = replyTo,
                mediaBase64 = base64,
                attachmentName = fileName,
                attachmentMimeType = "image/gif",
                replyToPreviewOverride = replyPreview
            )
            _mediaSendProgress.value = 1f
            delay(120L)
            _mediaSendProgress.value = null
            res.onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to send GIF" }
        }
    }

    fun sendStickerMessage(chat: ChatThread, sticker: StickerItem, replyTo: ChatMessage? = null) {
        clearOwnChatActivity(chat.id)
        viewModelScope.launch {
            _mediaSendProgress.value = 0.35f
            emojiRepo.recordStickerUsed(emojiPrefs.value, sticker.id)
            val senderName = myProfile.value?.displayName ?: authDisplayName
            val encodedMeta = "${sticker.emojiFallback}|${sticker.label}|${sticker.accentHex}|${if (sticker.animated) "1" else "0"}"
            val participantKeys = buildParticipantPublicKeysMap(chat)
            val replyPreview = replyTo?.let { decryptIfNeeded(chat, it).take(140) }
            val res = msgRepo.sendMessage(
                chat = chat,
                senderName = senderName,
                text = encodedMeta,
                messageType = "STICKER",
                participantPublicKeysByUid = participantKeys,
                replyTo = replyTo,
                mediaBase64 = sticker.imageBase64,
                mediaUrl = sticker.imageUrl,
                attachmentName = sticker.id,
                replyToPreviewOverride = replyPreview
            )
            _mediaSendProgress.value = null
            res.onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to send sticker" }
        }
    }

    fun recordEmojiUsed(emoji: String) {
        viewModelScope.launch { emojiRepo.recordEmojiUsed(emojiPrefs.value, emoji) }
    }

    fun clearRecentEmojis() {
        viewModelScope.launch {
            emojiRepo.clearRecentEmojis(emojiPrefs.value)
                .onSuccess { _bannerMessage.value = "Recent emoji history cleared" }
        }
    }

    fun loadGifs(query: String, category: String = "Trending") {
        viewModelScope.launch {
            _gifLoading.value = true
            _gifError.value = null
            when (val res = emojiRepo.fetchGifs(query, category)) {
                is GifFeedResult.Success -> {
                    _gifConfigRequired.value = false
                    _gifItems.value = res.items
                }
                is GifFeedResult.NotConfigured -> {
                    _gifConfigRequired.value = true
                    _gifItems.value = emptyList()
                }
                is GifFeedResult.Error -> {
                    _gifConfigRequired.value = false
                    _gifError.value = res.message
                }
            }
            _gifLoading.value = false
        }
    }

    fun toggleFavoriteSticker(stickerId: String) {
        viewModelScope.launch {
            emojiRepo.toggleFavoriteSticker(emojiPrefs.value, stickerId)
                .onSuccess { added ->
                    _bannerMessage.value = if (added) "Added to favorite stickers" else "Removed from favorites"
                }
        }
    }

    fun toggleStickerPackInstalled(packId: String) {
        viewModelScope.launch {
            emojiRepo.togglePackInstalled(emojiPrefs.value, packId)
                .onSuccess { installed ->
                    _bannerMessage.value = if (installed) "Sticker pack downloaded" else "Sticker pack removed"
                }
        }
    }

    fun createCustomStickerPack(
        title: String,
        description: String,
        stickers: List<StickerItem>,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val author = myProfile.value?.displayName ?: authDisplayName
            emojiRepo.createCustomStickerPack(title, description, author, stickers, emojiPrefs.value)
                .onSuccess {
                    _bannerMessage.value = "Custom sticker pack saved"
                    onDone()
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to create pack" }
        }
    }

    fun deleteCustomStickerPack(packId: String) {
        viewModelScope.launch {
            emojiRepo.deleteCustomStickerPack(packId, emojiPrefs.value)
                .onSuccess { _bannerMessage.value = "Sticker pack deleted" }
        }
    }

    fun markMessagesDelivered(
        chatId: String,
        messages: List<ChatMessage>,
        lastMessageId: String? = null,
        chatDeliveredToUids: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            msgRepo.markMessagesDelivered(chatId, messages, lastMessageId, chatDeliveredToUids)
        }
    }

    fun markMessagesRead(
        chatId: String,
        messages: List<ChatMessage>,
        lastMessageId: String? = null,
        chatDeliveredToUids: List<String> = emptyList(),
        chatReadByUids: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            msgRepo.markMessagesRead(
                chatId = chatId,
                messages = messages,
                readReceiptsEnabled = settings.value.readReceipts,
                lastMessageId = lastMessageId,
                chatDeliveredToUids = chatDeliveredToUids,
                chatReadByUids = chatReadByUids
            )
        }
    }

    fun observeMessageReactions(chatId: String, messageId: String): Flow<List<MessageReactionRecord>> {
        return msgRepo.observeMessageReactions(currentUserId, chatId, messageId)
            .catch { emit(emptyList()) }
    }

    fun toggleReaction(chatId: String, msg: ChatMessage, emoji: String) {
        viewModelScope.launch {
            val me = myProfile.value
            msgRepo.toggleReaction(
                chatId = chatId,
                message = msg,
                emoji = emoji,
                userName = me?.displayName ?: authDisplayName,
                userPhotoBase64 = me?.photoBase64
            )
            emojiRepo.recordEmojiUsed(emojiPrefs.value, emoji)
        }
    }

    fun pinChatMessage(chat: ChatThread, messageId: String?) {
        viewModelScope.launch {
            msgRepo.pinChatMessage(chat, messageId)
                .onSuccess {
                    _bannerMessage.value = if (messageId == null) "Message unpinned" else "Message pinned"
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Unable to pin message" }
        }
    }

    fun batchStarMessages(chatId: String, messages: List<ChatMessage>, star: Boolean) {
        viewModelScope.launch {
            msgRepo.batchStarMessages(chatId, messages, star)
                .onSuccess {
                    _bannerMessage.value = if (star) "Starred ${messages.size} message(s)" else "Removed stars"
                }
        }
    }

    fun batchDeleteMessagesForEveryone(chatId: String, messages: List<ChatMessage>) {
        viewModelScope.launch {
            val own = messages.filter { it.senderId == currentUserId && !it.deletedForEveryone }
            for (msg in own) {
                msgRepo.deleteMessageForEveryone(chatId, msg.id)
            }
            if (own.isNotEmpty()) {
                _bannerMessage.value = "Deleted ${own.size} message(s) for everyone"
            }
        }
    }

    fun toggleStar(chatId: String, msg: ChatMessage) {
        viewModelScope.launch { msgRepo.toggleStarMessage(chatId, msg) }
    }

    fun markViewOnceOpened(chatId: String, msg: ChatMessage) {
        viewModelScope.launch { msgRepo.markViewOnceOpened(chatId, msg) }
    }

    fun editMessage(chat: ChatThread, messageId: String, newText: String) {
        clearOwnChatActivity(chat.id)
        viewModelScope.launch {
            val participantKeys = buildParticipantPublicKeysMap(chat)
            msgRepo.editMessage(chat, messageId, newText, participantKeys)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to edit message" }
        }
    }

    fun deleteMessageForEveryone(chatId: String, messageId: String) {
        viewModelScope.launch { msgRepo.deleteMessageForEveryone(chatId, messageId) }
    }

    fun toggleChatFlag(chat: ChatThread, field: String, enabled: Boolean) {
        viewModelScope.launch { msgRepo.toggleChatFlag(chat, field, enabled) }
    }

    fun updateChatCategory(chatId: String, category: String) {
        viewModelScope.launch { msgRepo.updateChatCategory(chatId, category) }
    }

    fun updateGroupSettings(chatId: String, title: String, description: String, disappearingSeconds: Long, onlyAdminsCanSend: Boolean) {
        viewModelScope.launch {
            val res = msgRepo.updateGroupSettings(chatId, title, description, disappearingSeconds, onlyAdminsCanSend)
            res.onSuccess { _bannerMessage.value = "Group settings updated" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun addGroupMember(chat: ChatThread, uid: String) {
        viewModelScope.launch {
            msgRepo.addGroupMember(chat, uid).onSuccess { _bannerMessage.value = "Member added" }
        }
    }

    fun createPoll(chat: ChatThread, question: String, options: List<String>) {
        viewModelScope.launch {
            val senderName = myProfile.value?.displayName ?: authDisplayName
            msgRepo.createPoll(chat, senderName, question, options)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun votePoll(chatId: String, poll: ChatPoll, optionIndex: Int) {
        viewModelScope.launch { msgRepo.votePoll(chatId, poll, optionIndex) }
    }

    fun createEvent(chat: ChatThread, title: String, description: String, location: String, timeEpochMs: Long) {
        viewModelScope.launch {
            val senderName = myProfile.value?.displayName ?: authDisplayName
            msgRepo.createEvent(chat, senderName, title, description, location, timeEpochMs)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun toggleEventRsvp(chatId: String, event: ChatEvent) {
        viewModelScope.launch { msgRepo.toggleEventRsvp(chatId, event) }
    }

    fun createCommunity(name: String, description: String, announcement: String) {
        viewModelScope.launch {
            msgRepo.createCommunity(name, description, announcement)
                .onSuccess { _bannerMessage.value = "Community created" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun joinOrLeaveCommunity(community: Community) {
        viewModelScope.launch { msgRepo.joinOrLeaveCommunity(community) }
    }

    fun isStatusSeen(status: StatusUpdate): Boolean {
        if (status.userId == currentUserId) return true
        return (currentUserId in status.viewerUids) || (status.id in locallySeenStatusIds.value)
    }

    fun publishStatusSlides(context: Context, slides: List<StatusDraftSlide>, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            lastFailedStatusSlides = slides
            val profile = myProfile.value ?: UserProfile(userId = currentUserId, displayName = authDisplayName)
            val res = statusRepo.publishStatusSlides(
                context = context,
                slides = slides,
                myProfile = profile,
                settings = settings.value,
                contacts = contacts.value,
                onProgress = { prog -> _statusUploadProgress.value = prog }
            )
            res.onSuccess {
                lastFailedStatusSlides = emptyList()
                _statusUploadProgress.value = StatusUploadProgress()
                _bannerMessage.value = "Status shared for 24 hours"
                onSuccess()
            }.onFailure { err ->
                _statusUploadProgress.value = StatusUploadProgress(
                    isUploading = false,
                    errorMessage = err.localizedMessage ?: "Status upload failed. Tap retry."
                )
                _bannerMessage.value = err.localizedMessage ?: "Failed to publish status"
            }
        }
    }

    fun retryStatusUpload(context: Context) {
        val slides = lastFailedStatusSlides
        if (slides.isNotEmpty()) {
            publishStatusSlides(context, slides)
        }
    }

    fun dismissStatusUploadError() {
        _statusUploadProgress.value = StatusUploadProgress()
    }

    fun createStatus(statusType: String, caption: String, bgHex: String, mediaBase64: String? = null) {
        viewModelScope.launch {
            val profile = myProfile.value ?: UserProfile(userId = currentUserId, displayName = authDisplayName)
            val slide = StatusDraftSlide(
                statusType = statusType,
                bitmapBase64 = mediaBase64,
                caption = caption,
                backgroundColorHex = bgHex
            )
            statusRepo.publishStatusSlides(
                context = prefs.appContext,
                slides = listOf(slide),
                myProfile = profile,
                settings = settings.value,
                contacts = contacts.value,
                onProgress = {}
            ).onSuccess { _bannerMessage.value = "Status published for 24 hours" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    suspend fun loadStatusVideoUri(context: Context, status: StatusUpdate): Result<Uri> {
        return statusRepo.loadVideoPlayableUri(context, status)
    }

    fun observeStatusViewers(statusId: String): Flow<List<StatusViewerRecord>> {
        return statusRepo.observeStatusViewers(currentUserId, statusId)
            .catch { emit(emptyList()) }
    }

    fun markStatusViewed(status: StatusUpdate) {
        viewModelScope.launch {
            if (status.userId != currentUserId) {
                prefs.markStatusSeenLocally(currentUserId, status.id)
            }
            statusRepo.markStatusViewed(
                status = status,
                myProfile = myProfile.value,
                readReceiptsEnabled = settings.value.readReceipts
            )
        }
    }

    fun reactToStatus(status: StatusUpdate, emoji: String) {
        viewModelScope.launch {
            val me = myProfile.value ?: UserProfile(userId = currentUserId, displayName = authDisplayName)
            val users = (discoverableUsers.value as? UiState.Success)?.data ?: emptyList()
            val author = users.firstOrNull { it.userId == status.userId }
            val mutedOrBlocked = status.userId in settings.value.mutedStatusAuthorUids ||
                contacts.value.any { it.contactUid == status.userId && (it.blocked || it.muted) }
            statusRepo.reactAndNotifyStatus(
                status = status,
                emoji = emoji,
                myProfile = me,
                authorProfile = author,
                msgRepo = msgRepo,
                authorMutedOrBlocked = mutedOrBlocked
            ).onSuccess {
                _bannerMessage.value = "Sent $emoji reaction"
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to react"
            }
        }
    }

    fun replyToStatus(status: StatusUpdate, replyText: String, onChatOpened: (String) -> Unit = {}) {
        viewModelScope.launch {
            val me = myProfile.value ?: UserProfile(userId = currentUserId, displayName = authDisplayName)
            val users = (discoverableUsers.value as? UiState.Success)?.data ?: emptyList()
            val author = users.firstOrNull { it.userId == status.userId }
            val mutedOrBlocked = status.userId in settings.value.mutedStatusAuthorUids ||
                contacts.value.any { it.contactUid == status.userId && (it.blocked || it.muted) }
            statusRepo.replyToStatus(
                status = status,
                replyText = replyText,
                myProfile = me,
                authorProfile = author,
                msgRepo = msgRepo,
                authorMutedOrBlocked = mutedOrBlocked
            ).onSuccess { chatId ->
                _bannerMessage.value = "Reply sent to ${status.authorName}"
                onChatOpened(chatId)
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to send reply"
            }
        }
    }

    fun deleteStatus(status: StatusUpdate, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            statusRepo.deleteStatus(status)
                .onSuccess {
                    _bannerMessage.value = "Status deleted"
                    onDeleted()
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to delete status" }
        }
    }

    fun toggleMuteStatusAuthor(authorUid: String, muted: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            val updatedList = if (muted) {
                (current.mutedStatusAuthorUids + authorUid).distinct().take(500)
            } else {
                current.mutedStatusAuthorUids.filter { it != authorUid }
            }
            val updated = current.copy(mutedStatusAuthorUids = updatedList)
            authRepo.updateSettings(updated)
                .onSuccess {
                    _bannerMessage.value = if (muted) "Muted status updates" else "Unmuted status updates"
                }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun updateStatusPrivacy(
        mode: String,
        excludedUids: List<String>,
        includedUids: List<String>,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val updated = settings.value.copy(
                statusPrivacyMode = mode,
                statusExcludedUids = excludedUids.distinct().take(500),
                statusIncludedUids = includedUids.distinct().take(500)
            )
            authRepo.updateSettings(updated)
                .onSuccess {
                    statusRepo.syncActiveStatusesPrivacy(currentUserId, updated, contacts.value)
                    _bannerMessage.value = "Status privacy updated"
                    onDone()
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to update status privacy" }
        }
    }

    fun cleanupExpiredStatuses() {
        viewModelScope.launch {
            statusRepo.cleanupExpiredOwnStatuses(currentUserId)
        }
    }

    fun scheduleMessage(chatId: String, chatTitle: String, text: String, delayMinutes: Int) {
        viewModelScope.launch {
            val targetMs = System.currentTimeMillis() + delayMinutes * 60_000L
            msgRepo.scheduleMessage(chatId, chatTitle, text, targetMs)
                .onSuccess { _bannerMessage.value = "Message scheduled for $delayMinutes min from now" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun sendScheduledNow(sched: ScheduledMessage) {
        viewModelScope.launch {
            val chats = (chatsState.value as? UiState.Success)?.data ?: emptyList()
            val chat = chats.firstOrNull { it.id == sched.chatId }
            if (chat != null) {
                val senderName = myProfile.value?.displayName ?: authDisplayName
                msgRepo.dispatchScheduledMessageNow(sched, chat, senderName)
                    .onSuccess { _bannerMessage.value = "Scheduled message sent" }
            }
        }
    }

    fun cancelScheduledMessage(schedId: String) {
        viewModelScope.launch { msgRepo.cancelScheduledMessage(schedId) }
    }

    fun startCall(calleeId: String, calleeName: String, isVideo: Boolean, onCallStarted: (String) -> Unit) {
        viewModelScope.launch {
            val myName = myProfile.value?.displayName ?: authDisplayName
            callManager.startOutgoingCall(calleeId, calleeName, myName, isVideo)
                .onSuccess { callId -> onCallStarted(callId) }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Unable to start call" }
        }
    }

    fun answerCall(call: CallSession) {
        viewModelScope.launch { callManager.answerIncomingCall(call) }
    }

    fun endCall(callId: String, status: String = "ENDED", durationSec: Long = 0L) {
        viewModelScope.launch { callManager.declineOrEndCall(callId, status, durationSec) }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        photoBase64: String? = null,
        discoverable: Boolean = true,
        showOnlineStatus: Boolean = true,
        showLastSeen: Boolean = true,
        photoVisibility: String = "EVERYONE",
        lastSeenVisibility: String = "EVERYONE",
        aboutVisibility: String = "EVERYONE"
    ) {
        viewModelScope.launch {
            authRepo.updateProfile(
                displayName = displayName,
                username = username,
                bio = bio,
                photoBase64 = photoBase64,
                discoverable = discoverable,
                showOnlineStatus = showOnlineStatus,
                showLastSeen = showLastSeen,
                photoVisibility = photoVisibility,
                lastSeenVisibility = lastSeenVisibility,
                aboutVisibility = aboutVisibility
            )
                .onSuccess { _bannerMessage.value = "Profile updated" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun updatePrivateAccount(phone: String?, twoStep: Boolean, appLock: Boolean, defaultDialCode: String = "+92") {
        viewModelScope.launch {
            if (!phone.isNullOrBlank()) {
                authRepo.registerPhoneInDirectory(phone, defaultDialCode)
            }
            authRepo.updatePrivateAccount(phone, twoStep, appLock)
                .onSuccess { _bannerMessage.value = "Security settings saved" }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun updateSettings(newSettings: UserSettings) {
        viewModelScope.launch {
            authRepo.updateSettings(newSettings)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun lookupAndAddContact(queryInput: String, defaultDialCode: String = "+92", onFound: (UserProfile?) -> Unit) {
        viewModelScope.launch {
            val trimmed = queryInput.trim()
            val phoneMatch = if (trimmed.count { it.isDigit() } >= 7 && !trimmed.startsWith("@")) {
                authRepo.lookupByPhone(trimmed, defaultDialCode).getOrNull()
            } else null
            if (phoneMatch != null) {
                if (phoneMatch.userId != currentUserId) {
                    authRepo.saveContact(phoneMatch)
                }
                onFound(phoneMatch)
                return@launch
            }
            authRepo.lookupByUsername(trimmed)
                .onSuccess { profile ->
                    if (profile != null && profile.userId != currentUserId) {
                        authRepo.saveContact(profile)
                    }
                    onFound(profile)
                }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun syncDeviceContacts(context: Context, defaultDialCode: String = PhoneContactsHelper.defaultDialCode(context)) {
        viewModelScope.launch {
            _isSyncingContacts.value = true
            authRepo.syncPhoneContacts(context, defaultDialCode)
                .onSuccess { res ->
                    _contactSyncResult.value = res
                    _bannerMessage.value = "Found ${res.matched.size} ChatNova contact(s)"
                }
                .onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Failed to sync contacts"
                }
            _isSyncingContacts.value = false
        }
    }

    fun onComposerTextChanged(chat: ChatThread?, text: String) {
        if (chat == null || chat.id.isBlank()) return
        activeTrackedChat = chat
        if (!_isNetworkOnline.value) {
            typingDebounceJob?.cancel()
            typingIdleTimeoutJob?.cancel()
            localTypingActive = false
            return
        }
        if (text.isBlank()) {
            typingDebounceJob?.cancel()
            typingIdleTimeoutJob?.cancel()
            if (localTypingActive) {
                localTypingActive = false
                pushCurrentActivity(chat)
            }
            return
        }

        // Reset inactivity auto-hide timer on every keystroke
        typingIdleTimeoutJob?.cancel()
        typingIdleTimeoutJob = viewModelScope.launch {
            delay(ChatActivityResolver.TYPING_IDLE_TIMEOUT_MS)
            if (localTypingActive) {
                localTypingActive = false
                pushCurrentActivity(chat)
            }
        }

        if (localTypingActive) {
            val now = System.currentTimeMillis()
            if (now - lastActivityPushEpochMs >= ChatActivityResolver.HEARTBEAT_INTERVAL_MS) {
                pushCurrentActivity(chat)
            }
            return
        }

        typingDebounceJob?.cancel()
        typingDebounceJob = viewModelScope.launch {
            delay(ChatActivityResolver.TYPING_DEBOUNCE_MS)
            if (!localRecordingActive && _activeChatId.value == chat.id && _isNetworkOnline.value) {
                localTypingActive = true
                pushCurrentActivity(chat)
                ensureActivityHeartbeat(chat)
            }
        }
    }

    fun onVoiceRecordingChanged(chat: ChatThread?, active: Boolean) {
        if (chat == null || chat.id.isBlank()) {
            if (!active) clearOwnChatActivity(_activeChatId.value)
            return
        }
        activeTrackedChat = chat
        if (active) {
            typingDebounceJob?.cancel()
            typingIdleTimeoutJob?.cancel()
            localTypingActive = false
            if (!localRecordingActive) {
                localRecordingActive = true
                if (_isNetworkOnline.value) {
                    pushCurrentActivity(chat)
                    ensureActivityHeartbeat(chat)
                }
            }
        } else {
            if (localRecordingActive) {
                localRecordingActive = false
                pushCurrentActivity(chat)
            }
        }
    }

    fun clearOwnChatActivity(chatId: String?) {
        typingDebounceJob?.cancel()
        typingIdleTimeoutJob?.cancel()
        activityHeartbeatJob?.cancel()
        val hadActive = localTypingActive || localRecordingActive
        localTypingActive = false
        localRecordingActive = false
        activeTrackedChat = null
        if (hadActive && !chatId.isNullOrBlank() && _isNetworkOnline.value) {
            viewModelScope.launch {
                withContext(NonCancellable) {
                    msgRepo.clearChatActivity(chatId)
                }
            }
        }
    }

    private fun pushCurrentActivity(chat: ChatThread) {
        if (!_isNetworkOnline.value) return
        val typing = localTypingActive
        val recording = localRecordingActive
        lastActivityPushEpochMs = System.currentTimeMillis()
        if (!typing && !recording) {
            activityHeartbeatJob?.cancel()
            viewModelScope.launch {
                msgRepo.clearChatActivity(chat.id)
            }
        } else {
            viewModelScope.launch {
                msgRepo.upsertChatActivity(chat = chat, typing = typing, recording = recording)
            }
        }
    }

    private fun ensureActivityHeartbeat(chat: ChatThread) {
        if (activityHeartbeatJob?.isActive == true) return
        activityHeartbeatJob = viewModelScope.launch {
            while (isActive && (localTypingActive || localRecordingActive)) {
                delay(ChatActivityResolver.HEARTBEAT_INTERVAL_MS)
                val currentChat = activeTrackedChat
                if ((localTypingActive || localRecordingActive) &&
                    currentChat != null &&
                    currentChat.id == chat.id &&
                    _activeChatId.value == chat.id &&
                    _isNetworkOnline.value
                ) {
                    pushCurrentActivity(currentChat)
                } else {
                    break
                }
            }
        }
    }

    fun resolveHeaderStatus(
        chat: ChatThread?,
        peerUser: UserProfile?,
        nowEpochMs: Long,
        lastSeenFormatter: (com.google.firebase.Timestamp) -> String
    ): HeaderPresenceStatus {
        val profiles = participantProfiles.value
        val myContacts = contacts.value
        val nameMap = LinkedHashMap<String, String>()
        chat?.memberUids?.forEach { memberUid ->
            val contactName = myContacts.firstOrNull { it.contactUid == memberUid }?.displayName?.takeIf { it.isNotBlank() }
            val profileName = profiles[memberUid]?.displayName?.takeIf { it.isNotBlank() }
            val resolved = contactName ?: profileName
            if (!resolved.isNullOrBlank()) {
                nameMap[memberUid] = resolved
            }
        }
        return ChatActivityResolver.resolveHeaderStatus(
            chat = chat,
            currentUserId = currentUserId,
            activities = activeChatActivity.value,
            participantNames = nameMap,
            peerUser = peerUser,
            nowEpochMs = nowEpochMs,
            isNetworkOnline = _isNetworkOnline.value,
            lastSeenFormatter = lastSeenFormatter
        )
    }

    fun setTyping(chat: ChatThread, typing: Boolean) {
        if (typing) onComposerTextChanged(chat, "typing")
        else onComposerTextChanged(chat, "")
    }

    private fun checkCurrentNetworkOnline(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun registerNetworkMonitor() {
        runCatching {
            val cm = prefs.appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isNetworkOnline.value = true
                }

                override fun onLost(network: Network) {
                    val stillOnline = checkCurrentNetworkOnline(prefs.appContext)
                    _isNetworkOnline.value = stillOnline
                    if (!stillOnline) {
                        typingDebounceJob?.cancel()
                        typingIdleTimeoutJob?.cancel()
                        activityHeartbeatJob?.cancel()
                        localTypingActive = false
                        localRecordingActive = false
                    }
                }
            }
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    fun forwardMessage(
        targetChat: ChatThread,
        original: ChatMessage,
        decodedText: String,
        decodedMediaBase64: String? = null,
        decodedAttachmentName: String? = null,
        decodedAttachmentMimeType: String? = null
    ) {
        viewModelScope.launch {
            val senderName = myProfile.value?.displayName ?: authDisplayName
            val participantKeys = buildParticipantPublicKeysMap(targetChat)
            msgRepo.forwardMessage(
                targetChat = targetChat,
                senderName = senderName,
                original = original,
                decodedText = decodedText,
                decodedMediaBase64 = decodedMediaBase64,
                decodedAttachmentName = decodedAttachmentName,
                decodedAttachmentMimeType = decodedAttachmentMimeType,
                participantPublicKeysByUid = participantKeys
            )
                .onSuccess { _bannerMessage.value = "Message forwarded to ${targetChat.title}" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Forward failed" }
        }
    }

    fun fetchUserProfile(uid: String, onResult: (UserProfile?) -> Unit) {
        viewModelScope.launch {
            onResult(authRepo.getUserProfileById(uid).getOrNull())
        }
    }

    fun toggleBlockUser(targetUid: String, blocked: Boolean) {
        viewModelScope.launch {
            authRepo.toggleBlockContact(targetUid, blocked)
                .onSuccess { _bannerMessage.value = if (blocked) "Contact blocked" else "Contact unblocked" }
        }
    }

    fun toggleFavoriteContact(targetUid: String, favorite: Boolean) {
        viewModelScope.launch { authRepo.toggleFavoriteContact(targetUid, favorite) }
    }

    fun submitReport(targetId: String, targetType: String, reason: String) {
        viewModelScope.launch {
            msgRepo.submitReport(targetId, targetType, reason)
                .onSuccess { _bannerMessage.value = "Report submitted securely" }
        }
    }

    fun addVaultItem(title: String, content: String, itemType: String) {
        viewModelScope.launch {
            authRepo.addVaultItem(title, content, itemType)
                .onSuccess { _bannerMessage.value = "Saved to Private Vault" }
        }
    }

    fun deleteVaultItem(id: String) {
        viewModelScope.launch { authRepo.deleteVaultItem(id) }
    }

    fun revokeDevice(deviceId: String) {
        viewModelScope.launch {
            authRepo.revokeDevice(deviceId)
                .onSuccess { _bannerMessage.value = "Device session removed" }
        }
    }

    fun addReminderNotification(title: String, body: String, relatedId: String? = null) {
        viewModelScope.launch {
            msgRepo.createNotification(title, body, "REMINDER", relatedId)
                .onSuccess { _bannerMessage.value = "Reminder added to Notifications" }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { msgRepo.markNotificationRead(id) }
    }

    fun saveAppPin(pin: String) {
        viewModelScope.launch {
            prefs.savePin(currentUserId, pin)
            _bannerMessage.value = "App PIN saved"
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setBiometricEnabled(currentUserId, enabled)
            updatePrivateAccount(privateAccount.value?.phone, privateAccount.value?.twoStepEnabled ?: false, enabled)
        }
    }

    fun toggleChatLock(chatId: String, locked: Boolean) {
        viewModelScope.launch {
            prefs.toggleChatLock(currentUserId, chatId, locked)
            _bannerMessage.value = if (locked) "Chat locked" else "Chat unlocked"
        }
    }

    fun saveDraft(chatId: String, draft: String) {
        viewModelScope.launch { prefs.saveDraft(currentUserId, chatId, draft) }
    }

    fun saveChatTheme(chatId: String, wallpaper: String, bubbleColor: String) {
        viewModelScope.launch {
            prefs.saveChatTheme(currentUserId, chatId, wallpaper, bubbleColor)
            _bannerMessage.value = "Chat theme applied"
        }
    }

    fun deleteMyAccount(onDone: () -> Unit) {
        viewModelScope.launch {
            authRepo.deleteAccountData()
                .onSuccess { onDone() }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    override fun onCleared() {
        super.onCleared()
        typingDebounceJob?.cancel()
        typingIdleTimeoutJob?.cancel()
        activityHeartbeatJob?.cancel()
        val lastChatId = _activeChatId.value
        val hadActive = localTypingActive || localRecordingActive
        localTypingActive = false
        localRecordingActive = false
        if (hadActive && !lastChatId.isNullOrBlank()) {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                runCatching { msgRepo.clearChatActivity(lastChatId) }
            }
        }
        networkCallback?.let { cb ->
            runCatching {
                val cm = prefs.appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            }
        }
        networkCallback = null
        callManager.cleanupMedia()
    }

    companion object {
        private const val TAG = "ChatNovaVM"
        private const val LEGACY_ENCRYPTED_PLACEHOLDER = "End-to-end encrypted message"

        fun provideFactory(
            context: Context,
            currentUserId: String,
            displayName: String,
            email: String?
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appCtx = context.applicationContext
                val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                ChatNovaViewModel(
                    currentUserId = currentUserId,
                    authDisplayName = displayName,
                    authEmail = email,
                    authRepo = AuthAndProfileRepository(db),
                    msgRepo = MessagingRepository(db),
                    statusRepo = StatusRepository(db),
                    emojiRepo = EmojiGifStickerRepository(appCtx, db),
                    prefs = AppPreferences(appCtx),
                    callManager = WebRtcCallManager(appCtx, db)
                )
            }
        }
    }
}
