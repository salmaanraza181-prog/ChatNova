package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.E2EECryptoManager
import com.example.core.HeaderPresenceKind
import com.example.core.HeaderPresenceStatus
import com.example.core.QrCodeHelper
import com.example.core.VoiceAudioHelper
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.ui.components.ChatActionSheetRow
import com.example.ui.components.ChatAttachGridItem
import com.example.ui.components.ChatDoodleBackdrop
import com.example.ui.components.ChatEmojiMediaKeyboard
import com.example.ui.components.ChatEventCard
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.ChatNovaMessageBubble
import com.example.ui.components.ChatPollCard
import com.example.ui.components.CustomStickerPackCreatorDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StickerStoreBottomSheet
import com.example.ui.components.formatDateSeparator
import com.example.ui.components.formatMessageTime
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import com.example.ui.viewmodel.NovaAiViewModel
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.BreakIterator
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    chatId: String,
    viewModel: ChatNovaViewModel,
    novaAiViewModel: NovaAiViewModel,
    onBack: () -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenPeerProfile: (String) -> Unit,
    onOpenCallScreen: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val uid = viewModel.currentUserId

    LaunchedEffect(chatId) { viewModel.openChat(chatId) }
    DisposableEffect(chatId) { onDispose { viewModel.closeChat() } }

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessages.collectAsStateWithLifecycle()
    val polls by viewModel.activePolls.collectAsStateWithLifecycle()
    val events by viewModel.activeEvents.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val participantProfiles by viewModel.participantProfiles.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val activeChatActivity by viewModel.activeChatActivity.collectAsStateWithLifecycle()
    val activityClockTickMs by viewModel.activityClockTickMs.collectAsStateWithLifecycle()
    val isNetworkOnline by viewModel.isNetworkOnline.collectAsStateWithLifecycle()
    val keyRingRevision by viewModel.keyRingRevision.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val lockedChatIds by viewModel.lockedChatIds.collectAsStateWithLifecycle()
    val savedDraft by viewModel.prefs.observeDraft(uid, chatId).collectAsStateWithLifecycle("")
    val chatTheme by viewModel.prefs.observeChatTheme(uid, chatId).collectAsStateWithLifecycle("OBSIDIAN" to "EMERALD")
    val smartReplies by novaAiViewModel.smartReplies.collectAsStateWithLifecycle()
    val aiToolState by novaAiViewModel.toolState.collectAsStateWithLifecycle()
    val stickerState by novaAiViewModel.stickerState.collectAsStateWithLifecycle()

    val unicodeEmojis by viewModel.unicodeEmojis.collectAsStateWithLifecycle()
    val emojiPrefs by viewModel.emojiPrefs.collectAsStateWithLifecycle()
    val allStickerPacks by viewModel.allStickerPacks.collectAsStateWithLifecycle()
    val recentGifs by viewModel.recentGifs.collectAsStateWithLifecycle()
    val gifItems by viewModel.gifItems.collectAsStateWithLifecycle()
    val gifLoading by viewModel.gifLoading.collectAsStateWithLifecycle()
    val gifConfigRequired by viewModel.gifConfigRequired.collectAsStateWithLifecycle()
    val gifError by viewModel.gifError.collectAsStateWithLifecycle()
    val mediaSendProgress by viewModel.mediaSendProgress.collectAsStateWithLifecycle()

    val allChats = (chatsState as? UiState.Success)?.data ?: emptyList()
    val chat = allChats.firstOrNull { it.id == chatId }
    val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()
    val peerUid = chat?.memberUids?.firstOrNull { it != uid }
    val peerUser = peerUid?.let { participantProfiles[it] } ?: allUsers.firstOrNull { it.userId == peerUid }
    val chatTitle = when {
        chat == null -> "Chat"
        chat.chatType == "DIRECT" && peerUser != null -> peerUser.displayName
        else -> chat.title
    }
    val headerStatus = remember(
        chat,
        peerUser,
        activeChatActivity,
        activityClockTickMs,
        isNetworkOnline,
        participantProfiles,
        contacts
    ) {
        viewModel.resolveHeaderStatus(
            chat = chat,
            peerUser = peerUser,
            nowEpochMs = activityClockTickMs,
            lastSeenFormatter = { ts -> formatMessageTime(ts) }
        )
    }
    val isOnline = headerStatus.kind == HeaderPresenceKind.ONLINE ||
        (chat?.chatType == "DIRECT" && peerUser?.online == true && peerUser.showOnlineStatus)
    val isLocked = chatId in lockedChatIds

    // Cursor-aware TextFieldValue + fixed draft restoration (does not broadcast typing on open)
    var messageValue by remember(chatId) { mutableStateOf(TextFieldValue("")) }
    var restoredDraftForChat by remember(chatId) { mutableStateOf(false) }
    LaunchedEffect(savedDraft, chatId) {
        if (!restoredDraftForChat && savedDraft.isNotEmpty() && messageValue.text.isEmpty()) {
            messageValue = TextFieldValue(savedDraft, TextRange(savedDraft.length))
            restoredDraftForChat = true
        } else if (savedDraft.isNotEmpty()) {
            restoredDraftForChat = true
        }
    }

    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editingTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var pressedMsgForFloatingMenu by remember { mutableStateOf<Pair<ChatMessage, Rect>?>(null) }
    var reactionKeyboardTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var reactionSheetTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var infoDialogTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageIds by remember { mutableStateOf(setOf<String>()) }

    var forwardTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var previewImageBase64 by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showInChatSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showOnlyStarred by remember { mutableStateOf(false) }
    var showEmojiPanel by remember { mutableStateOf(false) }
    var showStickerStoreSheet by remember { mutableStateOf(false) }
    var showCreateStickerDialog by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showAiRewriteSheet by remember { mutableStateOf(false) }
    var showStickerDialog by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showSharedMediaDialog by remember { mutableStateOf(false) }
    var showKeySyncDialog by remember { mutableStateOf(false) }
    var viewOnceMode by remember { mutableStateOf(false) }
    var revealedViewOnceIds by remember { mutableStateOf(setOf<String>()) }

    val voiceHelper = remember(context) { VoiceAudioHelper(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    val liveRecordingAmplitudes = remember { mutableStateListOf<Float>() }
    var playingMsgId by remember { mutableStateOf<String?>(null) }
    var voiceProgress by remember { mutableFloatStateOf(0f) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    // Mark incoming messages as delivered & seen when viewing conversation online
    LaunchedEffect(messages, chat?.id, isNetworkOnline) {
        val currentChat = chat ?: return@LaunchedEffect
        if (messages.isNotEmpty() && isNetworkOnline) {
            viewModel.markMessagesDelivered(
                chatId = currentChat.id,
                messages = messages,
                lastMessageId = currentChat.lastMessageId,
                chatDeliveredToUids = currentChat.lastMessageDeliveredToUids
            )
            viewModel.markMessagesRead(
                chatId = currentChat.id,
                messages = messages,
                lastMessageId = currentChat.lastMessageId,
                chatDeliveredToUids = currentChat.lastMessageDeliveredToUids,
                chatReadByUids = currentChat.lastMessageReadByUids
            )
        }
    }

    // Sync voice recording indicator only while actual MediaRecorder recording is active
    LaunchedEffect(isRecording, chat?.id) {
        val currentChat = chat
        if (isRecording) {
            if (currentChat != null) {
                viewModel.onVoiceRecordingChanged(currentChat, true)
            }
            recordingElapsedMs = 0L
            liveRecordingAmplitudes.clear()
            while (isRecording) {
                delay(100L)
                recordingElapsedMs += 100L
                val amp = voiceHelper.currentAmplitude()
                if (liveRecordingAmplitudes.size >= 26) {
                    liveRecordingAmplitudes.removeAt(0)
                }
                liveRecordingAmplitudes.add(amp)
                if (recordingElapsedMs >= VoiceAudioHelper.MAX_RECORDING_SECONDS * 1000L) {
                    isRecording = false
                    viewModel.onVoiceRecordingChanged(currentChat, false)
                    val encoded = voiceHelper.stopAndEncodeBase64()
                    if (encoded != null && currentChat != null) {
                        val mins = encoded.second / 60
                        val secs = encoded.second % 60
                        val durLabel = "%d:%02d".format(mins, secs)
                        viewModel.sendMessage(
                            chat = currentChat,
                            text = "Voice note ($durLabel)",
                            messageType = "VOICE_NOTE",
                            mediaBase64 = encoded.first,
                            attachmentName = durLabel
                        )
                    } else {
                        viewModel.showBanner("Recording stopped: failed to capture audio")
                    }
                    break
                }
            }
        } else {
            viewModel.onVoiceRecordingChanged(currentChat, false)
        }
    }

    DisposableEffect(lifecycleOwner, chatId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (isRecording) {
                    isRecording = false
                    voiceHelper.stopRecording()
                }
                viewModel.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isRecording) {
                isRecording = false
                voiceHelper.stopRecording()
            }
            voiceHelper.stopPlayback()
            viewModel.clearOwnChatActivity(chatId)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    BackHandler(
        enabled = selectedMessageIds.isNotEmpty() || pressedMsgForFloatingMenu != null || showEmojiPanel
    ) {
        when {
            selectedMessageIds.isNotEmpty() -> selectedMessageIds = emptySet()
            pressedMsgForFloatingMenu != null -> pressedMsgForFloatingMenu = null
            showEmojiPanel -> {
                showEmojiPanel = false
                reactionKeyboardTarget = null
            }
        }
    }

    // Launchers
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null && chat != null) {
            val b64 = QrCodeHelper.compressUriToBase64(context, uri)
            if (b64 != null) {
                viewModel.sendMessage(
                    chat = chat,
                    text = if (viewOnceMode) "View-once photo" else "Photo",
                    messageType = "IMAGE",
                    replyTo = replyTarget,
                    mediaBase64 = b64,
                    viewOnce = viewOnceMode
                )
                replyTarget = null
                viewOnceMode = false
            } else {
                viewModel.showBanner("Unable to process selected image")
            }
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null && chat != null) {
            val b64 = QrCodeHelper.compressBitmapToBase64(bitmap)
            if (b64 != null) {
                viewModel.sendMessage(
                    chat = chat,
                    text = if (viewOnceMode) "View-once camera photo" else "Camera photo",
                    messageType = "IMAGE",
                    replyTo = replyTarget,
                    mediaBase64 = b64,
                    viewOnce = viewOnceMode
                )
                replyTarget = null
                viewOnceMode = false
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) cameraPreviewLauncher.launch(null)
        else viewModel.showBanner("Camera permission is required to capture photos")
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && chat != null) {
            scope.launch {
                val readRes = withContext(Dispatchers.IO) {
                    QrCodeHelper.readDocumentForChat(context, uri)
                }
                when {
                    readRes == null -> viewModel.showBanner("Unable to read selected document")
                    readRes.tooLargeForInline -> viewModel.showBanner(
                        "${readRes.fileName} (${QrCodeHelper.formatFileSize(readRes.sizeBytes)}) exceeds 225 KB inline limit."
                    )
                    else -> {
                        viewModel.sendDocumentMessage(
                            chat = chat,
                            docName = readRes.fileName,
                            mimeType = readRes.mimeType,
                            sizeBytes = readRes.sizeBytes,
                            base64 = readRes.base64,
                            replyTo = replyTarget
                        )
                        replyTarget = null
                    }
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (voiceHelper.startRecording()) {
                isRecording = true
                viewModel.onVoiceRecordingChanged(chat, true)
            } else {
                isRecording = false
                viewModel.onVoiceRecordingChanged(chat, false)
                viewModel.showBanner("Could not start microphone recording")
            }
        } else {
            isRecording = false
            viewModel.onVoiceRecordingChanged(chat, false)
            viewModel.showBanner("Microphone permission required for voice notes")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && chat != null) fetchAndSendLocation(context, chat, viewModel)
        else viewModel.showBanner("Location permission denied")
    }

    val bgGradient = when (chatTheme.first) {
        "EMERALD_MIST" -> Brush.verticalGradient(listOf(Color(0xFF071A11), colors.background, Color(0xFF050D09)))
        "MIDNIGHT_BLUE" -> Brush.verticalGradient(listOf(Color(0xFF071221), colors.background, Color(0xFF050912)))
        "ROYAL_VIOLET" -> Brush.verticalGradient(listOf(Color(0xFF170B24), colors.background, Color(0xFF09050F)))
        else -> Brush.verticalGradient(listOf(colors.background, colors.background))
    }

    val outgoingColor = when (chatTheme.second) {
        "CYAN" -> Color(0xFF0E4747)
        "VIOLET" -> Color(0xFF392359)
        "GOLD" -> Color(0xFF47370E)
        else -> colors.outgoingBubble
    }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .statusBarsPadding()
            ) {
                if (selectedMessageIds.isNotEmpty() && chat != null) {
                    // Multi-Select Contextual Top App Bar
                    val selectedMsgs = messages.filter { it.id in selectedMessageIds }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedMessageIds = emptySet() }) {
                            Icon(Icons.Filled.Close, "Clear selection", tint = colors.textPrimary)
                        }
                        Text(
                            text = "${selectedMsgs.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            val combined = selectedMsgs.joinToString("\n") {
                                "${it.senderName}: ${viewModel.decryptIfNeeded(chat, it)}"
                            }
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("ChatNova", combined))
                            viewModel.showBanner("Copied ${selectedMsgs.size} message(s)")
                            selectedMessageIds = emptySet()
                        }) {
                            Icon(Icons.Filled.ContentCopy, "Copy selected", tint = colors.textPrimary)
                        }
                        IconButton(onClick = {
                            val shouldStar = selectedMsgs.any { uid !in it.starredByUids }
                            viewModel.batchStarMessages(chatId, selectedMsgs, shouldStar)
                            selectedMessageIds = emptySet()
                        }) {
                            Icon(Icons.Filled.Star, "Star selected", tint = colors.warning)
                        }
                        selectedMsgs.firstOrNull()?.let { firstMsg ->
                            IconButton(onClick = {
                                forwardTarget = firstMsg
                                selectedMessageIds = emptySet()
                            }) {
                                Icon(Icons.AutoMirrored.Filled.Forward, "Forward", tint = colors.textPrimary)
                            }
                        }
                        if (selectedMsgs.any { it.senderId == uid && !it.deletedForEveryone }) {
                            IconButton(onClick = {
                                viewModel.batchDeleteMessagesForEveryone(chatId, selectedMsgs)
                                selectedMessageIds = emptySet()
                            }) {
                                Icon(Icons.Filled.Delete, "Delete selected", tint = colors.danger)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.saveDraft(chatId, messageValue.text)
                                onBack()
                            },
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (chat?.chatType == "GROUP") onOpenGroupInfo(chatId)
                                    else if (peerUid != null) onOpenPeerProfile(peerUid)
                                }
                                .padding(end = 6.dp)
                                .testTag("chat_header_profile"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatNovaAvatar(
                                name = chatTitle,
                                photoBase64 = peerUser?.photoBase64,
                                hue = peerUser?.avatarHue ?: 145L,
                                size = 42.dp,
                                storyRingColor = if (isOnline) colors.accent else null,
                                isGroup = chat?.chatType == "GROUP"
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chatTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                AnimatedContent(
                                    targetState = headerStatus,
                                    transitionSpec = {
                                        fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                                    },
                                    label = "chat_header_presence"
                                ) { status ->
                                    ChatHeaderPresenceSubtitle(status = status)
                                }
                            }
                        }

                        if (chat?.chatType == "DIRECT" && peerUid != null) {
                            IconButton(
                                onClick = { viewModel.startCall(peerUid, chatTitle, isVideo = true, onCallStarted = onOpenCallScreen) },
                                modifier = Modifier.testTag("chat_video_call_button")
                            ) {
                                Icon(Icons.Filled.Videocam, "Video call", tint = colors.textPrimary)
                            }
                            IconButton(
                                onClick = { viewModel.startCall(peerUid, chatTitle, isVideo = false, onCallStarted = onOpenCallScreen) },
                                modifier = Modifier.testTag("chat_audio_call_button")
                            ) {
                                Icon(Icons.Filled.Call, "Audio call", tint = colors.textPrimary)
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("chat_more_button")
                            ) {
                                Icon(Icons.Filled.MoreVert, "More", tint = colors.textPrimary)
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = colors.surfaceElevated
                            ) {
                                if (chat?.chatType == "GROUP") {
                                    DropdownMenuItem(
                                        text = { Text("Group Info & Settings", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Filled.Info, null, tint = colors.accent) },
                                        onClick = { showOverflowMenu = false; onOpenGroupInfo(chatId) }
                                    )
                                } else if (peerUid != null) {
                                    DropdownMenuItem(
                                        text = { Text("View Contact Profile", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Filled.Person, null, tint = colors.accent) },
                                        onClick = { showOverflowMenu = false; onOpenPeerProfile(peerUid) }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Search in Chat", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = colors.textPrimary) },
                                    onClick = { showOverflowMenu = false; showInChatSearch = !showInChatSearch }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (showOnlyStarred) "Show All Messages" else "Starred Messages", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.Star, null, tint = colors.warning) },
                                    onClick = { showOverflowMenu = false; showOnlyStarred = !showOnlyStarred }
                                )
                                DropdownMenuItem(
                                    text = { Text("Shared Media & Files", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.Image, null, tint = colors.textPrimary) },
                                    onClick = { showOverflowMenu = false; showSharedMediaDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Nova AI Summary", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, tint = colors.accent) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (chat != null) {
                                            val recent = messages.takeLast(25).map { "${it.senderName}: ${viewModel.decryptIfNeeded(chat, it)}" }
                                            novaAiViewModel.summarizeConversation(chatTitle, recent)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export Chat Summary", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.Share, null, tint = colors.textPrimary) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (chat != null) {
                                            val transcript = messages.joinToString("\n") {
                                                "[${formatMessageTime(it.createdAt)}] ${it.senderName}: ${viewModel.decryptIfNeeded(chat, it)}"
                                            }
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "ChatNova Export - $chatTitle")
                                                putExtra(Intent.EXTRA_TEXT, transcript.ifBlank { "No messages yet." })
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Export Chat"))
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Chat Theme & Wallpaper", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.Palette, null, tint = colors.textPrimary) },
                                    onClick = { showOverflowMenu = false; showThemeDialog = true }
                                )
                                if (chat != null) {
                                    val isFav = uid in chat.favoriteByUids
                                    val isPinned = uid in chat.pinnedByUids
                                    val isMuted = uid in chat.mutedByUids
                                    val isArchived = uid in chat.archivedByUids
                                    DropdownMenuItem(
                                        text = { Text(if (isFav) "Remove Favorite" else "Add to Favorites", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Filled.Star, null, tint = colors.accent) },
                                        onClick = { showOverflowMenu = false; viewModel.toggleChatFlag(chat, "favoriteByUids", !isFav) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isPinned) "Unpin Chat" else "Pin Chat", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = colors.textPrimary) },
                                        onClick = { showOverflowMenu = false; viewModel.toggleChatFlag(chat, "pinnedByUids", !isPinned) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isMuted) "Unmute Notifications" else "Mute Notifications", color = colors.textPrimary) },
                                        onClick = { showOverflowMenu = false; viewModel.toggleChatFlag(chat, "mutedByUids", !isMuted) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isArchived) "Unarchive Chat" else "Archive Chat", color = colors.textPrimary) },
                                        onClick = { showOverflowMenu = false; viewModel.toggleChatFlag(chat, "archivedByUids", !isArchived) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isLocked) "Unlock Chat" else "Lock Chat with PIN", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Filled.Lock, null, tint = colors.accent) },
                                        onClick = { showOverflowMenu = false; viewModel.toggleChatLock(chatId, !isLocked) }
                                    )
                                }
                                if (peerUid != null) {
                                    DropdownMenuItem(
                                        text = { Text("Block User", color = colors.danger) },
                                        leadingIcon = { Icon(Icons.Filled.Block, null, tint = colors.danger) },
                                        onClick = { showOverflowMenu = false; viewModel.toggleBlockUser(peerUid, true) }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Report Chat", color = colors.danger) },
                                    leadingIcon = { Icon(Icons.Filled.Report, null, tint = colors.danger) },
                                    onClick = { showOverflowMenu = false; viewModel.submitReport(chatId, "CHAT", "User reported conversation") }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showInChatSearch) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search messages...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.divider,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            )
                        )
                        IconButton(onClick = { showInChatSearch = false; searchQuery = "" }) {
                            Icon(Icons.Filled.Close, "Close search", tint = colors.textSecondary)
                        }
                    }
                }
                HorizontalDivider(color = colors.divider, thickness = 0.7.dp)
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(bgGradient)
                .imePadding()
                .navigationBarsPadding()
        ) {
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val containerWidthPx = with(density) { maxWidth.toPx() }

            ChatDoodleBackdrop(modifier = Modifier.fillMaxSize())

            Column(modifier = Modifier.fillMaxSize()) {
                if (chat == null) {
                    EmptyStateCard(
                        icon = Icons.Filled.Info,
                        title = "Loading conversation...",
                        subtitle = "Syncing encrypted messages from Cloud Firestore."
                    )
                    return@Column
                }

                val visibleMessages = remember(messages, searchQuery, showOnlyStarred, chat, keyRingRevision) {
                    messages.filter { msg ->
                        val text = viewModel.decryptIfNeeded(chat, msg)
                        val matchesSearch = searchQuery.isBlank() || text.contains(searchQuery, ignoreCase = true)
                        val matchesStar = !showOnlyStarred || uid in msg.starredByUids
                        matchesSearch && matchesStar
                    }
                }

                // Pinned Message Banner
                val pinnedMsg = remember(chat.pinnedMessageId, messages) {
                    chat.pinnedMessageId?.let { pid -> messages.firstOrNull { it.id == pid } }
                }
                if (pinnedMsg != null && !pinnedMsg.deletedForEveryone) {
                    Surface(
                        color = colors.surfaceElevated.copy(alpha = 0.96f),
                        border = BorderStroke(0.6.dp, colors.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val idx = visibleMessages.indexOfFirst { it.id == pinnedMsg.id }
                                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.PushPin, "Pinned", tint = colors.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pinned • ${pinnedMsg.senderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = viewModel.decryptIfNeeded(chat, pinnedMsg),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { viewModel.pinChatMessage(chat, null) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Filled.Close, "Unpin", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (polls.isNotEmpty() || events.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(if (polls.size + events.size == 1) 145.dp else 210.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(polls, key = { it.id }) { poll ->
                            ChatPollCard(poll = poll, uid = uid, onVote = { idx -> viewModel.votePoll(chatId, poll, idx) })
                        }
                        items(events, key = { it.id }) { evt ->
                            ChatEventCard(event = evt, uid = uid, onToggleRsvp = { viewModel.toggleEventRsvp(chatId, evt) })
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (visibleMessages.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.Chat,
                                title = "Start the conversation",
                                subtitle = "Messages in this chat are end-to-end encrypted. Send a message, voice note, GIF, sticker, or document."
                            )
                        }
                    } else {
                        items(visibleMessages.size, key = { visibleMessages[it].id }) { index ->
                            val msg = visibleMessages[index]
                            val prev = visibleMessages.getOrNull(index - 1)
                            val sep = formatDateSeparator(msg.createdAt)
                            val prevSep = prev?.let { formatDateSeparator(it.createdAt) }
                            if (index == 0 || sep != prevSep) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = colors.surfaceElevated.copy(alpha = 0.92f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(0.6.dp, colors.divider)
                                    ) {
                                        Text(
                                            text = sep,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            val isMine = msg.senderId == uid
                            val outcome = remember(msg.id, msg.ciphertextBase64, msg.ivBase64, msg.wrappedKeys, msg.deletedForEveryone, msg.edited, keyRingRevision) {
                                viewModel.resolveMessageDecryption(chat, msg)
                            }
                            val decodedText = when (outcome) {
                                is E2EECryptoManager.DecryptionOutcome.Success -> outcome.text
                                is E2EECryptoManager.DecryptionOutcome.Error -> outcome.message
                            }
                            val viewOnceRevealed = msg.id in revealedViewOnceIds
                            val isPlayingThis = playingMsgId == msg.id
                            val senderProfile = if (isMine) myProfile else participantProfiles[msg.senderId] ?: peerUser

                            ChatNovaMessageBubble(
                                message = msg,
                                decodedText = decodedText,
                                currentUserId = uid,
                                isMine = isMine,
                                outgoingColor = outgoingColor,
                                isGroup = chat.chatType == "GROUP",
                                senderPhotoBase64 = senderProfile?.photoBase64,
                                senderHue = senderProfile?.avatarHue ?: 145L,
                                viewOnceRevealed = viewOnceRevealed,
                                isPinnedMessage = chat.pinnedMessageId == msg.id,
                                isSelected = msg.id in selectedMessageIds,
                                selectionMode = selectedMessageIds.isNotEmpty(),
                                isPlayingVoice = isPlayingThis,
                                voiceProgress = if (isPlayingThis) voiceProgress else 0f,
                                playbackSpeed = playbackSpeed,
                                onSelectToggle = {
                                    selectedMessageIds = if (msg.id in selectedMessageIds) {
                                        selectedMessageIds - msg.id
                                    } else {
                                        selectedMessageIds + msg.id
                                    }
                                },
                                onLongPressWithBounds = { rect ->
                                    if (!msg.deletedForEveryone) {
                                        pressedMsgForFloatingMenu = msg to rect
                                    }
                                },
                                onRevealViewOnce = {
                                    revealedViewOnceIds = revealedViewOnceIds + msg.id
                                    viewModel.markViewOnceOpened(chatId, msg)
                                },
                                onPlayVoice = { b64 ->
                                    if (isPlayingThis) {
                                        voiceHelper.stopPlayback()
                                        playingMsgId = null
                                        voiceProgress = 0f
                                    } else {
                                        playingMsgId = msg.id
                                        voiceProgress = 0f
                                        voiceHelper.playBase64Audio(
                                            base64 = b64,
                                            speed = playbackSpeed,
                                            scope = scope,
                                            onProgress = { voiceProgress = it },
                                            onCompletion = {
                                                playingMsgId = null
                                                voiceProgress = 0f
                                            }
                                        )
                                    }
                                },
                                onCycleSpeed = {
                                    playbackSpeed = when (playbackSpeed) {
                                        1.0f -> 1.5f
                                        1.5f -> 2.0f
                                        else -> 1.0f
                                    }
                                    voiceHelper.updatePlaybackSpeed(playbackSpeed)
                                },
                                onForward = { forwardTarget = msg },
                                onOpenImage = { b64 -> previewImageBase64 = b64 },
                                onOpenLocation = { lat, lng ->
                                    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng")
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                },
                                onReactionSummaryClick = {
                                    reactionSheetTarget = msg
                                },
                                onDocumentError = { err ->
                                    viewModel.showBanner(err)
                                },
                                decryptionOutcome = outcome,
                                onRetryDecryption = { viewModel.retryDecryption() },
                                onOpenKeySync = { showKeySyncDialog = true }
                            )
                        }
                    }
                }

                // Nova AI Smart Replies bar
                if (smartReplies.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        smartReplies.forEach { reply ->
                            AssistChip(
                                onClick = {
                                    messageValue = TextFieldValue(reply, TextRange(reply.length))
                                    viewModel.saveDraft(chatId, reply)
                                    viewModel.onComposerTextChanged(chat, reply)
                                },
                                label = { Text(reply, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, tint = colors.accent, modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }
                }

                // Media / GIF / Document Send Progress Banner
                mediaSendProgress?.let { progress ->
                    Surface(color = colors.surfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Uploading & sending media...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                color = colors.accent,
                                trackColor = colors.surface,
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }

                // Reply / Edit Banner
                if (replyTarget != null || editingTarget != null) {
                    Surface(color = colors.surfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.width(3.dp).height(32.dp).background(colors.accent))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (editingTarget != null) "Editing message" else "Replying to ${replyTarget?.senderName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = editingTarget?.let { viewModel.decryptIfNeeded(chat, it) }
                                        ?: replyTarget?.let { viewModel.decryptIfNeeded(chat, it) } ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { replyTarget = null; editingTarget = null }) {
                                Icon(Icons.Filled.Close, "Cancel", tint = colors.textSecondary)
                            }
                        }
                    }
                }

                // Composer Bar OR Live Voice Recording Bar
                val canSend = !(chat.onlyAdminsCanSend && uid !in chat.adminUids)
                if (!canSend) {
                    Surface(color = colors.surface, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Only group admins can send messages here.",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else if (isRecording) {
                    LiveVoiceRecordingComposerBar(
                        elapsedMs = recordingElapsedMs,
                        maxSeconds = VoiceAudioHelper.MAX_RECORDING_SECONDS,
                        amplitudes = liveRecordingAmplitudes,
                        onCancel = {
                            isRecording = false
                            voiceHelper.stopRecording()
                            viewModel.onVoiceRecordingChanged(chat, false)
                            viewModel.showBanner("Voice recording cancelled")
                        },
                        onSend = {
                            isRecording = false
                            viewModel.onVoiceRecordingChanged(chat, false)
                            val encoded = voiceHelper.stopAndEncodeBase64()
                            if (encoded != null) {
                                val mins = encoded.second / 60
                                val secs = encoded.second % 60
                                val durLabel = "%d:%02d".format(mins, secs)
                                viewModel.sendMessage(
                                    chat = chat,
                                    text = "Voice note ($durLabel)",
                                    messageType = "VOICE_NOTE",
                                    mediaBase64 = encoded.first,
                                    attachmentName = durLabel
                                )
                            } else {
                                viewModel.showBanner("Voice clip was empty or too long")
                            }
                        }
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background.copy(alpha = 0.94f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Surface(
                            color = colors.surfaceElevated,
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(0.8.dp, colors.divider),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        reactionKeyboardTarget = null
                                        if (!showEmojiPanel) {
                                            keyboardController?.hide()
                                        }
                                        showEmojiPanel = !showEmojiPanel
                                    },
                                    modifier = Modifier.testTag("composer_emoji_button")
                                ) {
                                    Icon(
                                        imageVector = if (showEmojiPanel && reactionKeyboardTarget == null) {
                                            Icons.Filled.Keyboard
                                        } else {
                                            Icons.Filled.EmojiEmotions
                                        },
                                        contentDescription = "Emojis, GIFs & Stickers",
                                        tint = if (showEmojiPanel) colors.accent else colors.textSecondary
                                    )
                                }
                                BasicTextField(
                                    value = messageValue,
                                    onValueChange = {
                                        messageValue = it
                                        viewModel.saveDraft(chatId, it.text)
                                        viewModel.onComposerTextChanged(chat, it.text)
                                    },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 10.dp)
                                        .testTag("message_input_field"),
                                    decorationBox = { inner ->
                                        if (messageValue.text.isEmpty()) {
                                            Text(
                                                text = "Message...",
                                                color = colors.textMuted,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                        inner()
                                    }
                                )
                                IconButton(
                                    onClick = {
                                        val recent = messages.takeLast(12).map {
                                            "${it.senderName}: ${viewModel.decryptIfNeeded(chat, it)}"
                                        }
                                        novaAiViewModel.fetchSmartReplies(recent)
                                        if (messageValue.text.isNotBlank()) showAiRewriteSheet = true
                                    },
                                    modifier = Modifier.testTag("composer_ai_button")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, "Nova AI Assist", tint = colors.accent)
                                }
                                IconButton(
                                    onClick = { showAttachSheet = true },
                                    modifier = Modifier.testTag("composer_attach_button")
                                ) {
                                    Icon(Icons.Filled.AttachFile, "Attach", tint = colors.textSecondary)
                                }
                                IconButton(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                            PackageManager.PERMISSION_GRANTED
                                        if (granted) cameraPreviewLauncher.launch(null)
                                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                ) {
                                    Icon(Icons.Filled.CameraAlt, "Camera", tint = colors.textSecondary)
                                }
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        val startAudioRecording = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                if (voiceHelper.startRecording()) {
                                    isRecording = true
                                    viewModel.onVoiceRecordingChanged(chat, true)
                                } else {
                                    isRecording = false
                                    viewModel.onVoiceRecordingChanged(chat, false)
                                    viewModel.showBanner("Could not start microphone recording")
                                }
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .pointerInput(messageValue.text.isNotBlank(), chat.id, editingTarget?.id, replyTarget?.id) {
                                    detectTapGestures(
                                        onTap = {
                                            if (messageValue.text.isNotBlank()) {
                                                val cleanText = messageValue.text
                                                val editing = editingTarget
                                                viewModel.onComposerTextChanged(chat, "")
                                                if (editing != null) {
                                                    viewModel.editMessage(chat, editing.id, cleanText)
                                                    editingTarget = null
                                                } else {
                                                    viewModel.sendMessage(
                                                        chat = chat,
                                                        text = cleanText,
                                                        replyTo = replyTarget
                                                    )
                                                    replyTarget = null
                                                }
                                                messageValue = TextFieldValue("")
                                                viewModel.saveDraft(chatId, "")
                                            } else {
                                                startAudioRecording()
                                            }
                                        },
                                        onLongPress = {
                                            if (messageValue.text.isBlank()) {
                                                startAudioRecording()
                                            }
                                        }
                                    )
                                }
                                .testTag("send_or_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (messageValue.text.isNotBlank()) {
                                    Icons.AutoMirrored.Filled.Send
                                } else {
                                    Icons.Filled.Mic
                                },
                                contentDescription = "Send or Record Voice",
                                tint = colors.onAccent
                            )
                        }
                    }
                }

                // Complete Emoji / GIF / Sticker Keyboard Panel
                AnimatedVisibility(visible = showEmojiPanel) {
                    val isReactionPicker = reactionKeyboardTarget != null
                    ChatEmojiMediaKeyboard(
                        unicodeEmojis = unicodeEmojis,
                        emojiPrefs = emojiPrefs,
                        allStickerPacks = allStickerPacks,
                        recentGifs = recentGifs,
                        gifItems = gifItems,
                        gifLoading = gifLoading,
                        gifConfigRequired = gifConfigRequired,
                        gifError = gifError,
                        reactionMode = isReactionPicker,
                        onEmojiSelected = { emoji ->
                            val reactTarget = reactionKeyboardTarget
                            if (reactTarget != null) {
                                viewModel.toggleReaction(chatId, reactTarget, emoji)
                                reactionKeyboardTarget = null
                                showEmojiPanel = false
                            } else {
                                messageValue = insertEmojiAtCursor(messageValue, emoji)
                                viewModel.saveDraft(chatId, messageValue.text)
                                viewModel.onComposerTextChanged(chat, messageValue.text)
                                viewModel.recordEmojiUsed(emoji)
                            }
                        },
                        onBackspace = {
                            if (reactionKeyboardTarget == null) {
                                messageValue = deleteGraphemeBeforeCursor(messageValue)
                                viewModel.saveDraft(chatId, messageValue.text)
                                viewModel.onComposerTextChanged(chat, messageValue.text)
                            }
                        },
                        onSwitchToSystemKeyboard = {
                            showEmojiPanel = false
                            reactionKeyboardTarget = null
                            keyboardController?.show()
                        },
                        onClearRecentEmojis = { viewModel.clearRecentEmojis() },
                        onLoadGifs = { q, cat -> viewModel.loadGifs(q, cat) },
                        onGifSelected = { gif ->
                            viewModel.sendGifMessage(chat, gif, replyTarget)
                            replyTarget = null
                        },
                        onUploadGifBase64 = { fileName, b64 ->
                            viewModel.sendUploadedGifBase64(chat, fileName, b64, replyTarget)
                            replyTarget = null
                        },
                        onStickerSelected = { sticker ->
                            viewModel.sendStickerMessage(chat, sticker, replyTarget)
                            replyTarget = null
                        },
                        onToggleFavoriteSticker = { stickerId ->
                            viewModel.toggleFavoriteSticker(stickerId)
                        },
                        onOpenStickerStore = { showStickerStoreSheet = true },
                        onOpenCreateStickerPack = { showCreateStickerDialog = true },
                        onBanner = { msg -> viewModel.showBanner(msg) }
                    )
                }
            }

            // Anchored Long-Press Floating Reaction Toolbar + Action Menu Overlay
            pressedMsgForFloatingMenu?.let { (target, bubbleRect) ->
                val decoded = chat?.let { viewModel.decryptIfNeeded(it, target) } ?: target.text
                val myCurrentReaction = target.reactionsList
                    .firstOrNull { it.startsWith("$uid:") }
                    ?.substringAfter(':', "")

                val toolbarWidthPx = with(density) { 300.dp.toPx() }
                val toolbarHeightPx = with(density) { 54.dp.toPx() }
                val menuWidthPx = with(density) { 230.dp.toPx() }
                val approxMenuHeightPx = with(density) { 330.dp.toPx() }
                val marginPx = with(density) { 12.dp.toPx() }

                val rawX = if (target.senderId == uid) {
                    bubbleRect.right - toolbarWidthPx
                } else {
                    bubbleRect.left
                }
                val clampedX = rawX.coerceIn(marginPx, (containerWidthPx - toolbarWidthPx - marginPx).coerceAtLeast(marginPx))
                val aboveY = bubbleRect.top - toolbarHeightPx - with(density) { 80.dp.toPx() }
                val toolbarY = if (aboveY >= marginPx) {
                    aboveY
                } else {
                    (bubbleRect.bottom - with(density) { 60.dp.toPx() }).coerceIn(marginPx, (containerHeightPx - toolbarHeightPx - marginPx).coerceAtLeast(marginPx))
                }

                val menuX = (if (target.senderId == uid) bubbleRect.right - menuWidthPx else bubbleRect.left)
                    .coerceIn(marginPx, (containerWidthPx - menuWidthPx - marginPx).coerceAtLeast(marginPx))
                val menuBelowY = toolbarY + toolbarHeightPx + with(density) { 8.dp.toPx() }
                val menuY = if (menuBelowY + approxMenuHeightPx <= containerHeightPx - marginPx) {
                    menuBelowY
                } else {
                    (containerHeightPx - approxMenuHeightPx - marginPx).coerceAtLeast(marginPx)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.48f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { pressedMsgForFloatingMenu = null }
                        .testTag("floating_reaction_scrim")
                ) {
                    // Floating Reaction Pill Bar
                    Surface(
                        color = colors.surfaceElevated,
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .offset { IntOffset(clampedX.roundToInt(), toolbarY.roundToInt()) }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .testTag("floating_reaction_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("❤️", "👍", "😂", "😮", "😢", "🙏").forEach { emoji ->
                                val isMineReact = myCurrentReaction == emoji
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (isMineReact) colors.accent.copy(alpha = 0.25f) else Color.Transparent)
                                        .clickable {
                                            viewModel.toggleReaction(chatId, target, emoji)
                                            pressedMsgForFloatingMenu = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 22.sp)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.surface)
                                    .clickable {
                                        pressedMsgForFloatingMenu = null
                                        reactionKeyboardTarget = target
                                        keyboardController?.hide()
                                        showEmojiPanel = true
                                    }
                                    .testTag("reaction_plus_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Add, "More reaction emojis", tint = colors.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Contextual Message Actions Card
                    Surface(
                        color = colors.surfaceElevated,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.8.dp, colors.divider),
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .width(230.dp)
                            .offset { IntOffset(menuX.roundToInt(), menuY.roundToInt()) }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                                .padding(vertical = 6.dp, horizontal = 8.dp)
                        ) {
                            item {
                                ChatActionSheetRow(Icons.AutoMirrored.Filled.Send, "Reply") {
                                    replyTarget = target
                                    pressedMsgForFloatingMenu = null
                                }
                                ChatActionSheetRow(Icons.Filled.ContentCopy, "Copy") {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(ClipData.newPlainText("ChatNova", decoded))
                                    viewModel.showBanner("Copied to clipboard")
                                    pressedMsgForFloatingMenu = null
                                }
                                ChatActionSheetRow(Icons.AutoMirrored.Filled.Forward, "Forward") {
                                    forwardTarget = target
                                    pressedMsgForFloatingMenu = null
                                }
                                ChatActionSheetRow(
                                    Icons.Filled.Star,
                                    if (uid in target.starredByUids) "Unstar" else "Star"
                                ) {
                                    viewModel.toggleStar(chatId, target)
                                    pressedMsgForFloatingMenu = null
                                }
                                if (chat != null) {
                                    val isPinned = chat.pinnedMessageId == target.id
                                    ChatActionSheetRow(
                                        Icons.Filled.PushPin,
                                        if (isPinned) "Unpin Message" else "Pin Message"
                                    ) {
                                        viewModel.pinChatMessage(chat, if (isPinned) null else target.id)
                                        pressedMsgForFloatingMenu = null
                                    }
                                }
                                ChatActionSheetRow(Icons.Filled.SelectAll, "Select Multiple") {
                                    selectedMessageIds = selectedMessageIds + target.id
                                    pressedMsgForFloatingMenu = null
                                }
                                ChatActionSheetRow(Icons.Filled.Info, "Message Info") {
                                    infoDialogTarget = target
                                    pressedMsgForFloatingMenu = null
                                }
                                ChatActionSheetRow(Icons.Filled.NotificationsActive, "Remind Me") {
                                    viewModel.addReminderNotification("Message Reminder", "${target.senderName}: ${decoded.take(100)}", chatId)
                                    pressedMsgForFloatingMenu = null
                                }
                                ChatActionSheetRow(Icons.Filled.Translate, "AI Translate (Spanish)") {
                                    novaAiViewModel.translateMessage(decoded, "Spanish")
                                    pressedMsgForFloatingMenu = null
                                }
                                ChatActionSheetRow(Icons.Filled.AutoAwesome, "AI Explain") {
                                    novaAiViewModel.explainMessage(decoded)
                                    pressedMsgForFloatingMenu = null
                                }
                                val decodedVoiceB64 = chat?.let {
                                    (viewModel.resolveMessageDecryption(it, target) as? E2EECryptoManager.DecryptionOutcome.Success)?.mediaBase64
                                } ?: target.mediaBase64
                                if (target.messageType == "VOICE_NOTE" && !decodedVoiceB64.isNullOrBlank()) {
                                    ChatActionSheetRow(Icons.Filled.Mic, "AI Transcribe Voice") {
                                        novaAiViewModel.transcribeVoiceNote(decodedVoiceB64)
                                        pressedMsgForFloatingMenu = null
                                    }
                                }
                                if (target.senderId == uid && !target.deletedForEveryone && target.messageType == "TEXT") {
                                    ChatActionSheetRow(Icons.Filled.Edit, "Edit") {
                                        editingTarget = target
                                        messageValue = TextFieldValue(decoded, TextRange(decoded.length))
                                        pressedMsgForFloatingMenu = null
                                    }
                                }
                                if (target.senderId == uid && !target.deletedForEveryone) {
                                    ChatActionSheetRow(Icons.Filled.Delete, "Delete for Everyone", colors.danger) {
                                        viewModel.deleteMessageForEveryone(chatId, target.id)
                                        pressedMsgForFloatingMenu = null
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Reactions Breakdown Sheet
    reactionSheetTarget?.let { target ->
        val reactionRecords by remember(chatId, target.id) {
            viewModel.observeMessageReactions(chatId, target.id)
        }.collectAsStateWithLifecycle(initialValue = emptyList())

        val fallbackRecords = remember(target.reactionsList, allUsers, myProfile) {
            target.reactionsList.mapNotNull { entry ->
                val parts = entry.split(':', limit = 2)
                if (parts.size == 2) {
                    val reactorUid = parts[0]
                    val emoji = parts[1]
                    val user = if (reactorUid == uid) myProfile else allUsers.firstOrNull { it.userId == reactorUid }
                    Triple(reactorUid, user?.displayName ?: "Member", emoji)
                } else null
            }
        }

        ModalBottomSheet(
            onDismissRequest = { reactionSheetTarget = null },
            containerColor = colors.surfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Message Reactions",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(color = colors.divider)
                if (reactionRecords.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(reactionRecords, key = { it.userId }) { rec ->
                            val isMine = rec.userId == uid
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (isMine) {
                                            viewModel.toggleReaction(chatId, target, rec.emoji)
                                            reactionSheetTarget = null
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatNovaAvatar(
                                    name = rec.userName,
                                    photoBase64 = rec.userPhotoBase64,
                                    size = 38.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isMine) "You (tap to remove)" else rec.userName,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    rec.updatedAt?.let {
                                        Text(
                                            text = formatMessageTime(it),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                    }
                                }
                                Text(text = rec.emoji, fontSize = 22.sp)
                            }
                        }
                    }
                } else if (fallbackRecords.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(fallbackRecords, key = { it.first }) { (reactorUid, name, emoji) ->
                            val isMine = reactorUid == uid
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isMine) {
                                            viewModel.toggleReaction(chatId, target, emoji)
                                            reactionSheetTarget = null
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatNovaAvatar(name = name, size = 36.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = if (isMine) "You (tap to remove)" else name,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                } else {
                    Text("No reactions on this message.", color = colors.textSecondary)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Message Info Dialog (Delivered / Read / Encryption)
    infoDialogTarget?.let { infoMsg ->
        val peers = infoMsg.memberUids.filter { it != infoMsg.senderId }
        val readPeers = peers.filter { it in infoMsg.readByUids }
        val deliveredOnlyPeers = peers.filter { it in infoMsg.deliveredToUids && it !in infoMsg.readByUids }
        val pendingPeers = peers.filter { it !in infoMsg.deliveredToUids }

        fun resolveName(targetUid: String): String {
            return if (targetUid == uid) "You"
            else allUsers.firstOrNull { it.userId == targetUid }?.displayName ?: targetUid.take(8)
        }

        AlertDialog(
            onDismissRequest = { infoDialogTarget = null },
            containerColor = colors.surfaceElevated,
            title = { Text("Message Info", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Lock, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (infoMsg.encrypted) "End-to-End Encrypted (ECDH + AES-256-GCM)" else "Firestore Synced • ${formatMessageTime(infoMsg.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    HorizontalDivider(color = colors.divider)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.DoneAll, null, tint = colors.readTick, modifier = Modifier.size(16.dp))
                        Text("Seen by", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = if (readPeers.isEmpty()) "Not seen yet" else readPeers.joinToString(", ") { resolveName(it) },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.DoneAll, null, tint = colors.tickPending, modifier = Modifier.size(16.dp))
                        Text("Delivered to", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = if (deliveredOnlyPeers.isEmpty() && readPeers.isEmpty()) "Waiting for recipient connection" else (deliveredOnlyPeers + readPeers).distinct().joinToString(", ") { resolveName(it) },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    if (pendingPeers.isNotEmpty()) {
                        Text(
                            text = "Pending delivery: ${pendingPeers.joinToString(", ") { resolveName(it) }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.tickPending
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { infoDialogTarget = null }) { Text("Close", color = colors.accent) }
            }
        )
    }

    // Sticker Store Modal Bottom Sheet
    if (showStickerStoreSheet && chat != null) {
        StickerStoreBottomSheet(
            allPacks = allStickerPacks,
            prefs = emojiPrefs,
            onToggleInstall = { packId -> viewModel.toggleStickerPackInstalled(packId) },
            onCreateCustomPack = { title, desc, stickers, onDone ->
                viewModel.createCustomStickerPack(title, desc, stickers, onDone)
            },
            onDeleteCustomPack = { packId -> viewModel.deleteCustomStickerPack(packId) },
            onSelectSticker = { sticker ->
                viewModel.sendStickerMessage(chat, sticker, replyTarget)
                replyTarget = null
            },
            onDismiss = { showStickerStoreSheet = false }
        )
    }

    // Standalone Custom Sticker Pack Creator Dialog
    if (showCreateStickerDialog) {
        CustomStickerPackCreatorDialog(
            onDismiss = { showCreateStickerDialog = false },
            onSave = { title, desc, stickers ->
                viewModel.createCustomStickerPack(title, desc, stickers) {
                    showCreateStickerDialog = false
                }
            }
        )
    }

    // Forward Message Dialog
    forwardTarget?.let { orig ->
        val outcome = chat?.let { viewModel.resolveMessageDecryption(it, orig) }
        val successOut = outcome as? E2EECryptoManager.DecryptionOutcome.Success
        val decoded = successOut?.text ?: chat?.let { viewModel.decryptIfNeeded(it, orig) } ?: orig.text
        AlertDialog(
            onDismissRequest = { forwardTarget = null },
            containerColor = colors.surfaceElevated,
            title = { Text("Forward to Chat", color = colors.textPrimary) },
            text = {
                val otherChats = allChats.filter { it.id != chatId }
                if (otherChats.isEmpty()) {
                    Text("Start another conversation first to forward messages.", color = colors.textSecondary)
                } else {
                    LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(otherChats, key = { it.id }) { targetChat ->
                            Surface(
                                color = colors.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    viewModel.forwardMessage(
                                        targetChat = targetChat,
                                        original = orig,
                                        decodedText = decoded,
                                        decodedMediaBase64 = successOut?.mediaBase64,
                                        decodedAttachmentName = successOut?.attachmentName,
                                        decodedAttachmentMimeType = successOut?.attachmentMimeType
                                    )
                                    forwardTarget = null
                                }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ChatNovaAvatar(targetChat.title, size = 38.dp, isGroup = targetChat.chatType == "GROUP")
                                    Spacer(Modifier.width(10.dp))
                                    Text(targetChat.title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { forwardTarget = null }) { Text("Close", color = colors.accent) } }
        )
    }

    // Image Fullscreen Preview (off-main-thread decode)
    previewImageBase64?.let { imgB64 ->
        val bmp by produceState<Bitmap?>(initialValue = null, key1 = imgB64) {
            value = withContext(Dispatchers.Default) { QrCodeHelper.decodeBase64ToBitmap(imgB64) }
        }
        AlertDialog(
            onDismissRequest = { previewImageBase64 = null },
            containerColor = Color.Black,
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp!!.asImageBitmap(),
                        contentDescription = "Photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(380.dp)
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { previewImageBase64 = null }) { Text("Close", color = colors.accent) } }
        )
    }

    // Attachments Bottom Sheet
    if (showAttachSheet && chat != null) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }, containerColor = colors.surfaceElevated) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Send Media & Rich Content", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("View-Once", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                        Spacer(Modifier.width(6.dp))
                        Switch(checked = viewOnceMode, onCheckedChange = { viewOnceMode = it })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    ChatAttachGridItem(Icons.Filled.Image, "Gallery") {
                        showAttachSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    ChatAttachGridItem(Icons.Filled.CameraAlt, "Camera") {
                        showAttachSheet = false
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) cameraPreviewLauncher.launch(null)
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                    ChatAttachGridItem(Icons.AutoMirrored.Filled.InsertDriveFile, "Document") {
                        showAttachSheet = false
                        docPicker.launch(arrayOf("*/*"))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    ChatAttachGridItem(Icons.Filled.LocationOn, "Location") {
                        showAttachSheet = false
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (granted) fetchAndSendLocation(context, chat, viewModel)
                        else locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    ChatAttachGridItem(Icons.Filled.Poll, "Poll") {
                        showAttachSheet = false
                        showPollDialog = true
                    }
                    ChatAttachGridItem(Icons.Filled.Event, "Event") {
                        showAttachSheet = false
                        showEventDialog = true
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    ChatAttachGridItem(Icons.Filled.AutoAwesome, "AI Sticker") {
                        showAttachSheet = false
                        showStickerDialog = true
                    }
                    ChatAttachGridItem(Icons.Filled.ScheduleSend, "Schedule") {
                        showAttachSheet = false
                        showScheduleDialog = true
                    }
                    Spacer(Modifier.width(72.dp))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    aiToolState?.let { state ->
        AlertDialog(
            onDismissRequest = { novaAiViewModel.clearToolResult() },
            containerColor = colors.surfaceElevated,
            title = { Text("Nova AI", color = colors.accent) },
            text = {
                when (state) {
                    is UiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = colors.accent)
                        Spacer(Modifier.width(12.dp))
                        Text("Processing with Gemini...", color = colors.textPrimary)
                    }
                    is UiState.Success -> Text(state.data, color = colors.textPrimary)
                    is UiState.Error -> Text(state.message, color = colors.danger)
                }
            },
            confirmButton = { TextButton(onClick = { novaAiViewModel.clearToolResult() }) { Text("Done", color = colors.accent) } }
        )
    }

    if (showAiRewriteSheet) {
        AlertDialog(
            onDismissRequest = { showAiRewriteSheet = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Nova AI Draft Assistant", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Rewrite your current draft:", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    listOf("Make it polite and concise", "Make it friendly and warm", "Fix grammar and spelling", "Make it professional").forEach { instr ->
                        OutlinedButton(
                            onClick = {
                                showAiRewriteSheet = false
                                novaAiViewModel.rewriteDraft(messageValue.text, instr) { rewritten ->
                                    messageValue = TextFieldValue(rewritten, TextRange(rewritten.length))
                                    viewModel.onComposerTextChanged(chat, rewritten)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(instr, color = colors.accent) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAiRewriteSheet = false }) { Text("Close") } }
        )
    }

    if (showStickerDialog && chat != null) {
        var stickerPrompt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showStickerDialog = false; novaAiViewModel.clearStickerResult() },
            containerColor = colors.surfaceElevated,
            title = { Text("Nova AI Sticker Studio", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    OutlinedTextField(
                        value = stickerPrompt,
                        onValueChange = { stickerPrompt = it },
                        label = { Text("Describe a sticker (e.g. cyber cat)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    when (val st = stickerState) {
                        is UiState.Loading -> CircularProgressIndicator(color = colors.accent)
                        is UiState.Success -> Image(bitmap = st.data.asImageBitmap(), contentDescription = "AI Sticker", modifier = Modifier.size(160.dp).clip(RoundedCornerShape(16.dp)))
                        is UiState.Error -> Text(st.message, color = colors.danger, style = MaterialTheme.typography.bodySmall)
                        null -> {}
                    }
                }
            },
            confirmButton = {
                val generated = (stickerState as? UiState.Success)?.data
                if (generated != null) {
                    Button(
                        onClick = {
                            val b64 = QrCodeHelper.compressBitmapToBase64(generated, maxDim = 360, quality = 75)
                            viewModel.sendMessage(chat, "AI Sticker: $stickerPrompt", "AI_STICKER", mediaBase64 = b64)
                            novaAiViewModel.clearStickerResult()
                            showStickerDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                    ) { Text("Send Sticker") }
                } else {
                    Button(
                        onClick = { if (stickerPrompt.isNotBlank()) novaAiViewModel.generateSticker(stickerPrompt) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                    ) { Text("Generate") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showStickerDialog = false; novaAiViewModel.clearStickerResult() }) { Text("Cancel") }
            }
        )
    }

    if (showPollDialog && chat != null) {
        var question by remember { mutableStateOf("") }
        var opt1 by remember { mutableStateOf("") }
        var opt2 by remember { mutableStateOf("") }
        var opt3 by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPollDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Create Live Poll", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("Question") })
                    OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("Option 1") })
                    OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("Option 2") })
                    OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("Option 3 (optional)") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createPoll(chat, question, listOf(opt1, opt2, opt3).filter { it.isNotBlank() })
                        showPollDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Post Poll") }
            },
            dismissButton = { TextButton(onClick = { showPollDialog = false }) { Text("Cancel") } }
        )
    }

    if (showEventDialog && chat != null) {
        var evtTitle by remember { mutableStateOf("") }
        var evtLoc by remember { mutableStateOf("") }
        var evtDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEventDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Schedule Chat Event", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = evtTitle, onValueChange = { evtTitle = it }, label = { Text("Event Title") })
                    OutlinedTextField(value = evtLoc, onValueChange = { evtLoc = it }, label = { Text("Location / Link") })
                    OutlinedTextField(value = evtDesc, onValueChange = { evtDesc = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (evtTitle.isNotBlank()) {
                            viewModel.createEvent(chat, evtTitle, evtDesc, evtLoc, System.currentTimeMillis() + 86_400_000L)
                            showEventDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Create Event") }
            },
            dismissButton = { TextButton(onClick = { showEventDialog = false }) { Text("Cancel") } }
        )
    }

    if (showScheduleDialog && chat != null) {
        var schedText by remember { mutableStateOf(messageValue.text) }
        var delayMins by remember { mutableIntStateOf(15) }
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Schedule Message", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = schedText, onValueChange = { schedText = it }, label = { Text("Message to schedule") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 15, 60).forEach { mins ->
                            OutlinedButton(
                                onClick = { delayMins = mins },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (delayMins == mins) colors.accent.copy(alpha = 0.2f) else Color.Transparent
                                )
                            ) { Text("${mins}m", color = colors.accent) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (schedText.isNotBlank()) {
                            viewModel.scheduleMessage(chatId, chatTitle, schedText, delayMins)
                            messageValue = TextFieldValue("")
                            showScheduleDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Schedule") }
            },
            dismissButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") } }
        )
    }

    if (showThemeDialog && chat != null) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Customize Chat", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Wallpaper Style", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("OBSIDIAN", "EMERALD_MIST", "MIDNIGHT_BLUE", "ROYAL_VIOLET").forEach { wp ->
                            AssistChip(onClick = { viewModel.saveChatTheme(chatId, wp, chatTheme.second) }, label = { Text(wp.replace("_", " ")) })
                        }
                    }
                    Text("Bubble Accent", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("EMERALD", "CYAN", "VIOLET", "GOLD").forEach { col ->
                            AssistChip(onClick = { viewModel.saveChatTheme(chatId, chatTheme.first, col) }, label = { Text(col) })
                        }
                    }
                    Text("Smart Folder Category", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PERSONAL", "FAMILY", "FRIENDS", "WORK", "IMPORTANT").forEach { cat ->
                            AssistChip(onClick = { viewModel.updateChatCategory(chatId, cat) }, label = { Text(cat) })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Done", color = colors.accent) } }
        )
    }

    if (showSharedMediaDialog && chat != null) {
        val mediaMsgs = messages.filter {
            !it.mediaBase64.isNullOrBlank() ||
                !it.mediaCiphertextBase64.isNullOrBlank() ||
                !it.mediaUrl.isNullOrBlank() ||
                it.messageType in listOf("DOCUMENT", "IMAGE", "VIDEO", "VOICE_NOTE", "GIF")
        }
        AlertDialog(
            onDismissRequest = { showSharedMediaDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Shared Media & Files (${mediaMsgs.size})", color = colors.textPrimary) },
            text = {
                if (mediaMsgs.isEmpty()) {
                    Text("No shared media or documents in this conversation yet.", color = colors.textSecondary)
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(mediaMsgs, key = { it.id }) { m ->
                            val decodedName = (viewModel.resolveMessageDecryption(chat, m) as? E2EECryptoManager.DecryptionOutcome.Success)?.attachmentName
                                ?: m.attachmentName
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.surface).padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(if (m.messageType == "VOICE_NOTE") Icons.Filled.Mic else Icons.Filled.Image, null, tint = colors.accent)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(decodedName ?: m.messageType, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                                    Text("${m.senderName} • ${formatMessageTime(m.createdAt)}", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSharedMediaDialog = false }) { Text("Close", color = colors.accent) } }
        )
    }

    if (showKeySyncDialog) {
        var recoveryPassphrase by remember { mutableStateOf("") }
        var isRestoring by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showKeySyncDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Sync & Restore Encryption Keys", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your ChatNova recovery passphrase to restore your encrypted device keys, or back up this device's keys first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = recoveryPassphrase,
                        onValueChange = { recoveryPassphrase = it },
                        label = { Text("Recovery Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = recoveryPassphrase.length >= 4 && !isRestoring,
                    onClick = {
                        isRestoring = true
                        viewModel.restoreEncryptionKeys(recoveryPassphrase) { res ->
                            isRestoring = false
                            if (res.isSuccess) showKeySyncDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text(if (isRestoring) "Syncing..." else "Restore Keys")
                }
            },
            dismissButton = {
                TextButton(onClick = { showKeySyncDialog = false }) { Text("Close", color = colors.textSecondary) }
            }
        )
    }
}

@Composable
private fun LiveVoiceRecordingComposerBar(
    elapsedMs: Long,
    maxSeconds: Int,
    amplitudes: List<Float>,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(animation = tween(550), repeatMode = RepeatMode.Reverse),
        label = "rec_dot"
    )
    val totalSecs = (elapsedMs / 1000L).toInt().coerceIn(0, maxSeconds)
    val timeLabel = "%d:%02d".format(totalSecs / 60, totalSecs % 60)
    val maxLabel = "%d:%02d".format(maxSeconds / 60, maxSeconds % 60)
    val progress = (elapsedMs.toFloat() / (maxSeconds * 1000f)).coerceIn(0f, 1f)

    Surface(
        color = colors.surface,
        border = BorderStroke(0.8.dp, colors.accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("live_voice_recording_bar")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(40.dp).testTag("voice_record_cancel")
                ) {
                    Icon(Icons.Filled.Delete, "Cancel recording", tint = colors.danger)
                }

                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(colors.danger)
                )

                Text(
                    text = "$timeLabel / $maxLabel",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                // Live microphone amplitude waveform
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val bars = if (amplitudes.isEmpty()) List(20) { 0.14f } else amplitudes
                    bars.forEach { amp ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((amp * 24f).dp.coerceAtLeast(4.dp))
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.accent)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(onClick = onSend)
                        .testTag("voice_record_send"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Send voice note", tint = colors.onAccent)
                }
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = colors.accent,
                trackColor = colors.surfaceElevated,
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun ChatHeaderPresenceSubtitle(status: HeaderPresenceStatus) {
    val colors = LocalChatNovaColors.current
    when (status.kind) {
        HeaderPresenceKind.RECORDING -> {
            val pulseTransition = rememberInfiniteTransition(label = "header_mic_pulse")
            val micScale by pulseTransition.animateFloat(
                initialValue = 0.88f,
                targetValue = 1.18f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 550),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "mic_scale"
            )
            val micAlpha by pulseTransition.animateFloat(
                initialValue = 0.6f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 550),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "mic_alpha"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.testTag("chat_header_recording_indicator")
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = "Recording voice message",
                    tint = colors.accent,
                    modifier = Modifier
                        .size(14.dp)
                        .scale(micScale)
                        .alpha(micAlpha)
                )
                Text(
                    text = status.text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HeaderPresenceKind.TYPING -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.testTag("chat_header_typing_indicator")
            ) {
                Text(
                    text = status.text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                TypingThreeDotsIndicator(color = colors.accent)
            }
        }
        HeaderPresenceKind.ONLINE -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("chat_header_online_indicator")
            ) {
                Text(
                    text = status.text,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
            }
        }
        else -> {
            Text(
                text = status.text,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("chat_header_status_text")
            )
        }
    }
}

@Composable
private fun TypingThreeDotsIndicator(color: Color) {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf(0, 160, 320).forEachIndexed { idx, delayMs ->
            val progress by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 540, delayMillis = delayMs),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "typing_dot_$idx"
            )
            Box(
                modifier = Modifier
                    .size(4.5.dp)
                    .offset(y = (-(progress - 0.3f) * 3.5f).dp)
                    .alpha(progress)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

private fun insertEmojiAtCursor(current: TextFieldValue, emoji: String): TextFieldValue {
    val start = current.selection.start.coerceIn(0, current.text.length)
    val end = current.selection.end.coerceIn(0, current.text.length)
    val minIdx = minOf(start, end)
    val maxIdx = maxOf(start, end)
    val updated = buildString {
        append(current.text, 0, minIdx)
        append(emoji)
        append(current.text, maxIdx, current.text.length)
    }
    val newCursor = minIdx + emoji.length
    return TextFieldValue(updated, TextRange(newCursor))
}

private fun deleteGraphemeBeforeCursor(current: TextFieldValue): TextFieldValue {
    val text = current.text
    if (text.isEmpty()) return current
    val start = current.selection.start.coerceIn(0, text.length)
    val end = current.selection.end.coerceIn(0, text.length)
    if (start != end) {
        val minIdx = minOf(start, end)
        val maxIdx = maxOf(start, end)
        val updated = text.removeRange(minIdx, maxIdx)
        return TextFieldValue(updated, TextRange(minIdx))
    }
    if (start == 0) return current
    val prefix = text.substring(0, start)
    val boundary = BreakIterator.getCharacterInstance()
    boundary.setText(prefix)
    boundary.last()
    val prevIdx = boundary.previous().coerceAtLeast(0)
    val updated = text.removeRange(prevIdx, start)
    return TextFieldValue(updated, TextRange(prevIdx))
}

@SuppressLint("MissingPermission")
private fun fetchAndSendLocation(context: Context, chat: ChatThread, viewModel: ChatNovaViewModel) {
    val fused = LocationServices.getFusedLocationProviderClient(context)
    fused.lastLocation
        .addOnSuccessListener { loc ->
            if (loc != null) {
                viewModel.sendMessage(
                    chat = chat,
                    text = "Shared location: %.4f, %.4f".format(loc.latitude, loc.longitude),
                    messageType = "LOCATION",
                    latitude = loc.latitude,
                    longitude = loc.longitude
                )
            } else {
                viewModel.showBanner("Unable to get current GPS fix. Try enabling location outdoors.")
            }
        }
        .addOnFailureListener {
            viewModel.showBanner("Location unavailable")
        }
}
