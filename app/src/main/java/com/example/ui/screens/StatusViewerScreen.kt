package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.core.QrCodeHelper
import com.example.core.StatusMediaHelper
import com.example.core.VoiceAudioHelper
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun StatusViewerScreen(
    statusId: String,
    viewModel: ChatNovaViewModel,
    onOpenChat: (String) -> Unit,
    onOpenPeerProfile: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalChatNovaColors.current
    val scope = rememberCoroutineScope()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()

    val allStatuses = (statusesState as? UiState.Success)?.data ?: emptyList()
    val initialStatus = remember(allStatuses, statusId) { allStatuses.firstOrNull { it.id == statusId } }

    // Organize statuses cleanly into author playlists matching the user's entry point
    val playlists = remember(allStatuses, initialStatus?.userId) {
        if (initialStatus == null) return@remember emptyList()
        val grouped = allStatuses.groupBy { it.userId }.map { (authorUid, list) ->
            authorUid to list.sortedWith(
                compareBy<StatusUpdate> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    .thenBy { it.slideOrder }
            )
        }
        val firstPair = grouped.firstOrNull { it.first == initialStatus.userId }
        val restPairs = grouped.filter { it.first != initialStatus.userId }
        listOfNotNull(firstPair) + restPairs
    }

    var authorIdx by remember(statusId) { mutableIntStateOf(0) }
    var slideIdx by remember(statusId) {
        val list = playlists.firstOrNull()?.second ?: emptyList()
        val idx = list.indexOfFirst { it.id == statusId }.coerceAtLeast(0)
        mutableIntStateOf(idx)
    }

    val currentAuthorGroup = playlists.getOrNull(authorIdx)
    val currentSlides = currentAuthorGroup?.second ?: emptyList()
    val status = currentSlides.getOrNull(slideIdx) ?: initialStatus

    var isPaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var slideProgress by remember { mutableFloatStateOf(0f) }
    var replyText by remember { mutableStateOf("") }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showViewersSheet by remember { mutableStateOf(false) }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var videoLoading by remember { mutableStateOf(false) }
    var videoError by remember { mutableStateOf<String?>(null) }

    val neonEmerald = Color(0xFF00E676)
    val voiceHelper = remember { VoiceAudioHelper(context) }
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
        }
    }

    fun goNextSlideOrAuthor() {
        if (slideIdx + 1 < currentSlides.size) {
            slideIdx += 1
            slideProgress = 0f
        } else if (authorIdx + 1 < playlists.size) {
            authorIdx += 1
            slideIdx = 0
            slideProgress = 0f
        } else {
            onBack()
        }
    }

    fun goPrevSlideOrAuthor() {
        if (slideIdx > 0) {
            slideIdx -= 1
            slideProgress = 0f
        } else if (authorIdx > 0) {
            authorIdx -= 1
            val prevSlides = playlists.getOrNull(authorIdx)?.second ?: emptyList()
            slideIdx = (prevSlides.size - 1).coerceAtLeast(0)
            slideProgress = 0f
        } else {
            slideProgress = 0f
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceHelper.stopPlayback()
            exoPlayer.release()
        }
    }

    // Mark viewed + load video or voice media whenever active slide changes
    LaunchedEffect(status?.id) {
        slideProgress = 0f
        voiceHelper.stopPlayback()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        videoUri = null
        videoError = null

        val active = status ?: return@LaunchedEffect
        viewModel.markStatusViewed(active)

        when (active.statusType) {
            "VIDEO" -> {
                videoLoading = true
                val res = viewModel.loadStatusVideoUri(context, active)
                videoLoading = false
                res.onSuccess { uri ->
                    videoUri = uri
                    exoPlayer.setMediaItem(MediaItem.fromUri(uri))
                    exoPlayer.volume = if (isMuted) 0f else 1f
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = !isPaused && !showViewersSheet
                }.onFailure { err ->
                    videoError = err.localizedMessage ?: "Unable to play video."
                }
            }
            "VOICE" -> {
                val b64 = active.mediaBase64
                if (!b64.isNullOrBlank() && !isMuted) {
                    voiceHelper.playBase64Audio(
                        base64 = b64,
                        scope = scope,
                        onProgress = { p -> slideProgress = p },
                        onCompletion = {
                            if (!isPaused && !showViewersSheet) {
                                goNextSlideOrAuthor()
                            }
                        }
                    )
                }
            }
        }
    }

    // Apply mute / pause changes dynamically to ExoPlayer
    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
        if (isMuted) voiceHelper.stopPlayback()
    }

    LaunchedEffect(isPaused, showViewersSheet, showMoreMenu) {
        val activePause = isPaused || showViewersSheet || showMoreMenu
        if (status?.statusType == "VIDEO") {
            exoPlayer.playWhenReady = !activePause
        }
    }

    // Auto-advance timer & video playback listener
    LaunchedEffect(status?.id, isPaused, showViewersSheet, showMoreMenu, videoUri) {
        val active = status ?: return@LaunchedEffect
        if (active.statusType == "VIDEO") {
            while (status?.id == active.id) {
                val dur = exoPlayer.duration.takeIf { it > 0L } ?: (active.durationSeconds * 1000L)
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                slideProgress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                if (exoPlayer.playbackState == Player.STATE_ENDED && !isPaused && !showViewersSheet) {
                    goNextSlideOrAuthor()
                    break
                }
                delay(60L)
            }
        } else if (active.statusType != "VOICE" || active.mediaBase64.isNullOrBlank() || isMuted) {
            val totalMs = (active.durationSeconds.coerceIn(4, 30)) * 1000L
            val stepMs = 50L
            while (slideProgress < 1f && status?.id == active.id) {
                if (!isPaused && !showViewersSheet && !showMoreMenu) {
                    slideProgress = (slideProgress + stepMs.toFloat() / totalMs.toFloat()).coerceAtMost(1f)
                    if (slideProgress >= 1f) {
                        goNextSlideOrAuthor()
                        break
                    }
                }
                delay(stepMs)
            }
        }
    }

    if (status == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF080B0A))
                .statusBarsPadding()
                .padding(20.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopEnd)) {
                Icon(Icons.Filled.Close, "Close", tint = Color.White)
            }
            Text("Status expired or unavailable.", color = Color.White, modifier = Modifier.align(Alignment.Center))
        }
        return
    }

    val isOwner = status.userId == viewModel.currentUserId
    val isAuthorMuted = status.userId in settings.mutedStatusAuthorUids
    val viewersList by remember(status.id, isOwner) {
        if (isOwner) viewModel.observeStatusViewers(status.id) else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val bgStart = runCatching { Color(android.graphics.Color.parseColor(status.backgroundColorHex)) }.getOrElse { Color(0xFF0B3B24) }
    val bgEnd = status.backgroundColorEndHex?.let {
        runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull()
    } ?: bgStart
    val textColor = runCatching { Color(android.graphics.Color.parseColor(status.textColorHex)) }.getOrElse { Color.White }

    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgStart, bgEnd)))
            .pointerInput(status.id, authorIdx, slideIdx) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    },
                    onTap = { offset ->
                        if (offset.x < size.width * 0.32f) {
                            goPrevSlideOrAuthor()
                        } else {
                            goNextSlideOrAuthor()
                        }
                    }
                )
            }
            .pointerInput(authorIdx, playlists.size) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulated = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccumulated += dragAmount },
                    onDragEnd = {
                        if (dragAccumulated < -120f && authorIdx + 1 < playlists.size) {
                            authorIdx += 1
                            slideIdx = 0
                            slideProgress = 0f
                        } else if (dragAccumulated > 120f && authorIdx > 0) {
                            authorIdx -= 1
                            slideIdx = 0
                            slideProgress = 0f
                        }
                    }
                )
            }
    ) {
        // 1. Main Media / Text Content Area
        when (status.statusType) {
            "VIDEO" -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (videoUri != null) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            update = { view -> view.player = exoPlayer },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val thumb = remember(status.mediaBase64) { QrCodeHelper.decodeBase64ToBitmap(status.mediaBase64) }
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = "Video poster",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (videoLoading) {
                            CircularProgressIndicator(color = neonEmerald)
                        } else if (videoError != null) {
                            Surface(color = Color.Black.copy(alpha = 0.7f), shape = RoundedCornerShape(12.dp)) {
                                Text(videoError ?: "", color = Color.White, modifier = Modifier.padding(14.dp))
                            }
                        }
                    }
                }
            }

            "IMAGE" -> {
                val bmp = remember(status.mediaBase64) { QrCodeHelper.decodeBase64ToBitmap(status.mediaBase64) }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = status.caption,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            "VOICE" -> {
                val bars = remember(status.mediaBase64) { VoiceAudioHelper.sampleWaveform(status.mediaBase64, 30) }
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    ChatNovaAvatar(
                        name = status.authorName,
                        photoBase64 = status.authorPhotoBase64,
                        size = 86.dp,
                        storyRingColor = neonEmerald
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        bars.forEachIndexed { idx, amp ->
                            val frac = idx.toFloat() / bars.size.toFloat()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height((amp * 46f).dp.coerceAtLeast(6.dp))
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (frac <= slideProgress) neonEmerald else Color.White.copy(alpha = 0.35f))
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Mic, null, tint = neonEmerald)
                        Text(
                            text = if (isMuted) "Audio muted" else "Playing voice status",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            else -> {
                val fontFam = when (status.fontStyle) {
                    "CLASSIC" -> FontFamily.Serif
                    "MONO" -> FontFamily.Monospace
                    "HANDWRITTEN" -> FontFamily.Cursive
                    else -> FontFamily.SansSerif
                }
                val tAlign = when (status.textAlignment) {
                    "START" -> TextAlign.Start
                    "END" -> TextAlign.End
                    else -> TextAlign.Center
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!status.stickerTag.isNullOrBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, neonEmerald.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = status.stickerTag,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = status.caption,
                        color = textColor,
                        fontSize = if (status.caption.length > 140) 22.sp else 29.sp,
                        lineHeight = if (status.caption.length > 140) 30.sp else 38.sp,
                        fontFamily = fontFam,
                        fontWeight = if (status.fontStyle == "MODERN") FontWeight.Bold else FontWeight.Medium,
                        fontStyle = if (status.fontStyle == "CLASSIC") FontStyle.Italic else FontStyle.Normal,
                        textAlign = tAlign,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Top Progress Segments & Author Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                currentSlides.forEachIndexed { idx, _ ->
                    val segProgress = when {
                        idx < slideIdx -> 1f
                        idx == slideIdx -> slideProgress
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { segProgress },
                        color = neonEmerald,
                        trackColor = Color.White.copy(alpha = 0.3f),
                        modifier = Modifier
                            .weight(1f)
                            .height(3.2.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChatNovaAvatar(
                    name = status.authorName,
                    photoBase64 = status.authorPhotoBase64,
                    size = 42.dp,
                    storyRingColor = neonEmerald
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOwner) "My Status" else status.authorName,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = StatusMediaHelper.formatRelativeStatusTime(status.createdAt?.toDate()?.time),
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                if (status.statusType == "VIDEO" || status.statusType == "VOICE") {
                    IconButton(onClick = { isMuted = !isMuted }) {
                        Icon(
                            imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                            tint = Color.White
                        )
                    }
                }

                IconButton(onClick = { isPaused = !isPaused }) {
                    Icon(
                        imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = if (isPaused) "Resume" else "Pause",
                        tint = Color.White
                    )
                }

                Box {
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(Icons.Filled.MoreVert, "Status options", tint = Color.White)
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = colors.surfaceElevated
                    ) {
                        if (isOwner) {
                            DropdownMenuItem(
                                text = { Text("Viewed by (${maxOf(status.viewerUids.size, viewersList.size)})", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Filled.Visibility, null, tint = neonEmerald) },
                                onClick = { showMoreMenu = false; showViewersSheet = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Status", color = colors.danger) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = colors.danger) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.deleteStatus(status) { onBack() }
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(if (isAuthorMuted) "Unmute Updates" else "Mute Updates", color = colors.textPrimary) },
                                leadingIcon = {
                                    Icon(if (isAuthorMuted) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff, null, tint = colors.textSecondary)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.toggleMuteStatusAuthor(status.userId, !isAuthorMuted)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("View Profile", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Filled.Person, null, tint = colors.textSecondary) },
                                onClick = { showMoreMenu = false; onOpenPeerProfile(status.userId) }
                            )
                        }
                    }
                }

                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.Close, "Close", tint = Color.White)
                }
            }
        }

        // 3. Bottom Caption + Owner Viewers Pill OR Contact Reply & Emoji Reactions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (status.statusType != "TEXT" && status.caption.isNotBlank()) {
                Text(
                    text = status.caption,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            if (isOwner) {
                val count = maxOf(status.viewerUids.size, viewersList.size)
                Surface(
                    color = Color(0xFF141B18),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, neonEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { showViewersSheet = true }
                        .testTag("status_viewers_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Visibility, null, tint = neonEmerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (count == 1) "1 view • Tap for details" else "$count views • Tap for details",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                // Emoji quick reactions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("❤️", "🔥", "😂", "👏", "😮", "🙏").forEach { emoji ->
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = CircleShape,
                            modifier = Modifier.clickable { viewModel.reactToStatus(status, emoji) }
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 22.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Reply bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("Reply to ${status.authorName}...", color = Color.White.copy(alpha = 0.65f)) },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = neonEmerald,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                            focusedContainerColor = Color.Black.copy(alpha = 0.55f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.55f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_reply_input")
                    )
                    IconButton(
                        onClick = {
                            val clean = replyText.trim()
                            if (clean.isNotEmpty()) {
                                replyText = ""
                                viewModel.replyToStatus(status, clean) { chatId ->
                                    onOpenChat(chatId)
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(neonEmerald)
                            .testTag("status_reply_send_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Send reply", tint = Color.Black)
                    }
                }
            }
        }
    }

    if (showViewersSheet && isOwner) {
        val users = (usersState as? UiState.Success)?.data ?: emptyList()
        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            containerColor = colors.surfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val count = maxOf(status.viewerUids.size, viewersList.size)
                    Text(
                        text = "Viewed by $count",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    if (!settings.readReceipts) {
                        Text(
                            text = "Read receipts are OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }

                if (viewersList.isEmpty() && status.viewerUids.isEmpty()) {
                    Text(
                        text = "No viewers yet. Contacts who have Read Receipts enabled appear here when they watch.",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else if (viewersList.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(viewersList, key = { it.viewerUid }) { rec ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatNovaAvatar(
                                    name = rec.viewerName,
                                    photoBase64 = rec.viewerPhotoBase64,
                                    size = 44.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.viewerName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = StatusMediaHelper.formatRelativeStatusTime(rec.viewedAtEpochMs),
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (!rec.reactionEmoji.isNullOrBlank()) {
                                    Text(rec.reactionEmoji, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(status.viewerUids) { vUid ->
                            val u = users.firstOrNull { it.userId == vUid }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatNovaAvatar(
                                    name = u?.displayName ?: "Contact",
                                    photoBase64 = u?.photoBase64,
                                    size = 42.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(u?.displayName ?: "ChatNova Contact", color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
