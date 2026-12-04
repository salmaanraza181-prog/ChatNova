package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DrawStrokeData
import com.example.core.QrCodeHelper
import com.example.core.StatusMediaHelper
import com.example.core.StickerOverlayData
import com.example.core.TextOverlayData
import com.example.core.VoiceAudioHelper
import com.example.data.model.StatusDraftSlide
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PhotoEditState(
    val rawBitmap: Bitmap? = null,
    val strokes: List<DrawStrokeData> = emptyList(),
    val textOverlays: List<TextOverlayData> = emptyList(),
    val stickers: List<StickerOverlayData> = emptyList()
)

@Composable
fun StatusCreatorScreen(
    viewModel: ChatNovaViewModel,
    onOpenTextStatusEditor: () -> Unit,
    onOpenStatusPrivacy: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalChatNovaColors.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.statusUploadProgress.collectAsStateWithLifecycle()

    val slides = remember { mutableStateListOf<StatusDraftSlide>() }
    var activeIndex by remember { mutableIntStateOf(0) }
    val photoStates = remember { mutableStateMapOf<String, PhotoEditState>() }

    var showCameraDialog by remember { mutableStateOf(false) }
    var cameraStartVideo by remember { mutableStateOf(false) }
    var showPreviewModal by remember { mutableStateOf(false) }
    var drawMode by remember { mutableStateOf(false) }
    var activeBrushHex by remember { mutableStateOf("#00E676") }
    var showOverlayInput by remember { mutableStateOf(false) }
    var overlayTextDraft by remember { mutableStateOf("") }
    var overlayColorHex by remember { mutableStateOf("#FFFFFF") }
    var showEmojiStickerTray by remember { mutableStateOf(false) }

    // Voice recorder state
    val voiceHelper = remember { VoiceAudioHelper(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var voiceRecordSecs by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose { voiceHelper.stopRecording() }
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            voiceRecordSecs = 0
            while (isRecordingVoice && voiceRecordSecs < 45) {
                delay(1000L)
                voiceRecordSecs += 1
            }
            if (isRecordingVoice) {
                val res = voiceHelper.stopAndEncodeBase64()
                isRecordingVoice = false
                if (res != null) {
                    val newSlide = StatusDraftSlide(
                        statusType = "VOICE",
                        voiceBase64 = res.first,
                        durationSeconds = res.second.coerceIn(3, 60),
                        backgroundColorHex = "#0B3B24",
                        backgroundColorEndHex = "#04160D",
                        caption = "Voice status (${res.second}s)"
                    )
                    slides.add(newSlide)
                    activeIndex = slides.lastIndex
                }
            }
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isRecordingVoice = voiceHelper.startRecording()
        } else {
            viewModel.showBanner("Microphone permission is needed for Voice Status.")
        }
    }

    fun addMediaUriSlide(uri: Uri, forceVideo: Boolean? = null) {
        scope.launch {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVideo = forceVideo ?: (mime.startsWith("video/") || uri.toString().endsWith(".mp4", true))
            if (isVideo) {
                val (thumbB64, secs) = withContext(Dispatchers.IO) {
                    StatusMediaHelper.extractVideoMetadata(context, uri)
                }
                val bytesOk = withContext(Dispatchers.IO) {
                    StatusMediaHelper.readUriBytesCapped(context, uri, 3_500_000) != null
                }
                if (!bytesOk) {
                    viewModel.showBanner("Please pick a shorter video under 3.5 MB.")
                    return@launch
                }
                slides.add(
                    StatusDraftSlide(
                        statusType = "VIDEO",
                        mediaUri = uri,
                        videoThumbnailBase64 = thumbB64,
                        durationSeconds = secs.coerceIn(3, 60),
                        backgroundColorHex = "#080B0A"
                    )
                )
                activeIndex = slides.lastIndex
            } else {
                val bmp = withContext(Dispatchers.IO) {
                    StatusMediaHelper.decodeUriBitmap(context, uri, 1080)
                }
                if (bmp == null) {
                    viewModel.showBanner("Could not load selected photo.")
                    return@launch
                }
                val b64 = withContext(Dispatchers.IO) {
                    QrCodeHelper.compressBitmapToBase64(bmp, maxDim = 820, quality = 74)
                }
                val newSlide = StatusDraftSlide(
                    statusType = "IMAGE",
                    mediaUri = uri,
                    bitmapBase64 = b64,
                    durationSeconds = 6,
                    backgroundColorHex = "#080B0A"
                )
                photoStates[newSlide.localId] = PhotoEditState(rawBitmap = bmp)
                slides.add(newSlide)
                activeIndex = slides.lastIndex
            }
        }
    }

    val multiMediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        uris.forEach { addMediaUriSlide(it) }
    }

    val currentSlide = slides.getOrNull(activeIndex)
    val currentPhotoState = currentSlide?.let { photoStates[it.localId] }
    val bgPalette = listOf("#080B0A", "#0B3B24", "#102A43", "#3B1347", "#4A1A1A", "#4A3A0D")
    val drawPalette = listOf("#00E676", "#FFFFFF", "#FF5252", "#FFD740", "#40C4FF", "#E040FB")
    val emojiStickers = listOf("🔥", "❤️", "😂", "✨", "🎉", "💎", "😎", "💚", "🚀", "🌙")

    val privacyLabel = when (settings.statusPrivacyMode) {
        "MY_CONTACTS_EXCEPT" -> "Except ${settings.statusExcludedUids.size}"
        "ONLY_SHARE_WITH" -> "Only ${settings.statusIncludedUids.size}"
        else -> "My Contacts"
    }

    val neonEmerald = Color(0xFF00E676)
    val activeBg = currentSlide?.let {
        runCatching { Color(android.graphics.Color.parseColor(it.backgroundColorHex)) }.getOrNull()
    } ?: Color(0xFF080B0A)

    Scaffold(
        containerColor = activeBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Close + Tool Buttons (when editing) + Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(Icons.Filled.Close, "Close", tint = Color.White)
                }

                if (currentSlide != null) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (currentSlide.statusType == "IMAGE") {
                            IconButton(
                                onClick = {
                                    val ratios = listOf("Original", "1:1", "4:5", "9:16")
                                    val nextRatio = ratios[(ratios.indexOf(currentSlide.cropRatioLabel) + 1) % ratios.size]
                                    slides[activeIndex] = currentSlide.copy(cropRatioLabel = nextRatio)
                                    viewModel.showBanner("Crop: $nextRatio")
                                },
                                modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                            ) {
                                Icon(Icons.Filled.Crop, "Crop photo", tint = Color.White)
                            }
                            IconButton(
                                onClick = {
                                    slides[activeIndex] = currentSlide.copy(
                                        rotationDegrees = (currentSlide.rotationDegrees + 90) % 360
                                    )
                                },
                                modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                            ) {
                                Icon(Icons.Filled.RotateRight, "Rotate 90", tint = Color.White)
                            }
                            IconButton(
                                onClick = { drawMode = !drawMode },
                                modifier = Modifier.clip(CircleShape).background(
                                    if (drawMode) neonEmerald else Color.Black.copy(alpha = 0.45f)
                                )
                            ) {
                                Icon(Icons.Filled.Brush, "Draw on photo", tint = if (drawMode) Color.Black else Color.White)
                            }
                            IconButton(
                                onClick = { showOverlayInput = true },
                                modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                            ) {
                                Icon(Icons.Filled.TextFields, "Add text overlay", tint = Color.White)
                            }
                            IconButton(
                                onClick = { showEmojiStickerTray = !showEmojiStickerTray },
                                modifier = Modifier.clip(CircleShape).background(
                                    if (showEmojiStickerTray) neonEmerald else Color.Black.copy(alpha = 0.45f)
                                )
                            ) {
                                Icon(
                                    Icons.Filled.EmojiEmotions,
                                    "Add emoji or sticker",
                                    tint = if (showEmojiStickerTray) Color.Black else Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val nextBg = bgPalette[(bgPalette.indexOf(currentSlide.backgroundColorHex) + 1) % bgPalette.size]
                                slides[activeIndex] = currentSlide.copy(backgroundColorHex = nextBg)
                            },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                        ) {
                            Icon(Icons.Filled.Palette, "Background color", tint = Color.White)
                        }

                        IconButton(
                            onClick = { showPreviewModal = true },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                        ) {
                            Icon(Icons.Filled.Visibility, "Preview status", tint = neonEmerald)
                        }
                    }
                } else {
                    Text(
                        text = "Create Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.clickable(onClick = onOpenStatusPrivacy)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.Lock, null, tint = neonEmerald, modifier = Modifier.size(14.dp))
                            Text(privacyLabel, color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Center Stage: Option Hub when empty OR Interactive Editor Canvas when slide selected
            if (currentSlide == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Choose what to share",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Add multiple photos, videos, voice notes, or text slides",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(22.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CreatorOptionTile(
                                icon = Icons.Filled.CameraAlt,
                                title = "Camera",
                                subtitle = "Photo or Video",
                                accent = neonEmerald,
                                modifier = Modifier.weight(1f).testTag("creator_opt_camera")
                            ) {
                                cameraStartVideo = false
                                showCameraDialog = true
                            }
                            CreatorOptionTile(
                                icon = Icons.Filled.PhotoLibrary,
                                title = "Gallery",
                                subtitle = "Photos & Videos",
                                accent = Color(0xFF40C4FF),
                                modifier = Modifier.weight(1f).testTag("creator_opt_gallery")
                            ) {
                                multiMediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CreatorOptionTile(
                                icon = Icons.Filled.TextFields,
                                title = "Text Status",
                                subtitle = "Fonts & Gradients",
                                accent = Color(0xFFFFD54F),
                                modifier = Modifier.weight(1f).testTag("creator_opt_text")
                            ) {
                                onOpenTextStatusEditor()
                            }
                            CreatorOptionTile(
                                icon = Icons.Filled.Videocam,
                                title = "Video Status",
                                subtitle = "Record or Pick",
                                accent = Color(0xFFFF6E6E),
                                modifier = Modifier.weight(1f).testTag("creator_opt_video")
                            ) {
                                cameraStartVideo = true
                                showCameraDialog = true
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CreatorOptionTile(
                                icon = Icons.Filled.PhotoLibrary,
                                title = "Photo Status",
                                subtitle = "Crop, Draw & Text",
                                accent = Color(0xFFB388FF),
                                modifier = Modifier.weight(1f).testTag("creator_opt_photo")
                            ) {
                                multiMediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            CreatorOptionTile(
                                icon = if (isRecordingVoice) Icons.Filled.Stop else Icons.Filled.Mic,
                                title = if (isRecordingVoice) "Stop (${voiceRecordSecs}s)" else "Voice Status",
                                subtitle = if (isRecordingVoice) "Tap to finish" else "Record Audio",
                                accent = if (isRecordingVoice) Color(0xFFFF5252) else neonEmerald,
                                modifier = Modifier.weight(1f).testTag("creator_opt_voice")
                            ) {
                                if (isRecordingVoice) {
                                    val res = voiceHelper.stopAndEncodeBase64()
                                    isRecordingVoice = false
                                    if (res != null) {
                                        slides.add(
                                            StatusDraftSlide(
                                                statusType = "VOICE",
                                                voiceBase64 = res.first,
                                                durationSeconds = res.second.coerceIn(3, 60),
                                                backgroundColorHex = "#0B3B24",
                                                backgroundColorEndHex = "#04160D",
                                                caption = "Voice update (${res.second}s)"
                                            )
                                        )
                                        activeIndex = slides.lastIndex
                                    }
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) isRecordingVoice = voiceHelper.startRecording()
                                    else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                    }
                }
            } else {
                // Active slide stage
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    when (currentSlide.statusType) {
                        "IMAGE" -> {
                            val editedBitmap = remember(
                                currentPhotoState?.rawBitmap,
                                currentSlide.rotationDegrees,
                                currentSlide.cropRatioLabel
                            ) {
                                currentPhotoState?.rawBitmap?.let { raw ->
                                    val rotated = StatusMediaHelper.rotateBitmap(raw, currentSlide.rotationDegrees)
                                    StatusMediaHelper.cropBitmapAspect(rotated, currentSlide.cropRatioLabel)
                                }
                            }
                            var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.Black)
                            ) {
                                if (editedBitmap != null) {
                                    Image(
                                        bitmap = editedBitmap.asImageBitmap(),
                                        contentDescription = "Edited photo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                // Live Draw + Sticker + Text Overlay preview canvas
                                val strokes = currentPhotoState?.strokes ?: emptyList()
                                val textOverlays = currentPhotoState?.textOverlays ?: emptyList()
                                val stickers = currentPhotoState?.stickers ?: emptyList()

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (drawMode) {
                                                Modifier.pointerInput(currentSlide.localId, activeBrushHex) {
                                                    detectDragGestures(
                                                        onDragStart = { start ->
                                                            activePoints = listOf(
                                                                (start.x / size.width).coerceIn(0f, 1f) to
                                                                    (start.y / size.height).coerceIn(0f, 1f)
                                                            )
                                                        },
                                                        onDrag = { change, _ ->
                                                            change.consume()
                                                            val pt = (change.position.x / size.width).coerceIn(0f, 1f) to
                                                                (change.position.y / size.height).coerceIn(0f, 1f)
                                                            activePoints = activePoints + pt
                                                        },
                                                        onDragEnd = {
                                                            if (activePoints.size >= 2) {
                                                                val colorInt = android.graphics.Color.parseColor(activeBrushHex)
                                                                val cur = photoStates[currentSlide.localId] ?: PhotoEditState()
                                                                photoStates[currentSlide.localId] = cur.copy(
                                                                    strokes = cur.strokes + DrawStrokeData(activePoints, colorInt)
                                                                )
                                                            }
                                                            activePoints = emptyList()
                                                        }
                                                    )
                                                }
                                            } else Modifier
                                        )
                                ) {
                                    fun drawStroke(pts: List<Pair<Float, Float>>, color: Color) {
                                        if (pts.size < 2) return
                                        val path = Path().apply {
                                            moveTo(pts.first().first * size.width, pts.first().second * size.height)
                                            for (i in 1 until pts.size) {
                                                lineTo(pts[i].first * size.width, pts[i].second * size.height)
                                            }
                                        }
                                        drawPath(
                                            path = path,
                                            color = color,
                                            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                    }
                                    strokes.forEach { s -> drawStroke(s.points, Color(s.colorInt)) }
                                    if (activePoints.size >= 2) {
                                        drawStroke(activePoints, Color(android.graphics.Color.parseColor(activeBrushHex)))
                                    }
                                }

                                // Render text overlays & stickers cleanly in preview
                                stickers.forEach { st ->
                                    Text(
                                        text = st.emoji,
                                        fontSize = 42.sp,
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 48.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    textOverlays.forEach { ov ->
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = ov.text,
                                                color = Color(ov.colorInt),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 20.sp,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                // Draw mode palette strip
                                if (drawMode) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(10.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        drawPalette.forEach { hex ->
                                            val c = Color(android.graphics.Color.parseColor(hex))
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(c)
                                                    .border(
                                                        width = if (activeBrushHex == hex) 2.5.dp else 1.dp,
                                                        color = Color.White,
                                                        shape = CircleShape
                                                    )
                                                    .clickable { activeBrushHex = hex }
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val cur = photoStates[currentSlide.localId] ?: return@IconButton
                                                if (cur.strokes.isNotEmpty()) {
                                                    photoStates[currentSlide.localId] = cur.copy(strokes = cur.strokes.dropLast(1))
                                                }
                                            },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Undo, "Undo stroke", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        "VIDEO" -> {
                            val thumbBmp = remember(currentSlide.videoThumbnailBase64) {
                                QrCodeHelper.decodeBase64ToBitmap(currentSlide.videoThumbnailBase64)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF101412)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumbBmp != null) {
                                    Image(
                                        bitmap = thumbBmp.asImageBitmap(),
                                        contentDescription = "Video thumbnail",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    shape = CircleShape
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, null, tint = neonEmerald)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Video Ready (${currentSlide.durationSeconds}s)",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        "VOICE" -> {
                            val bars = remember(currentSlide.voiceBase64) {
                                VoiceAudioHelper.sampleWaveform(currentSlide.voiceBase64, 28)
                            }
                            Surface(
                                color = Color(0xFF10281B),
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, neonEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(Icons.Filled.Mic, null, tint = neonEmerald, modifier = Modifier.size(44.dp))
                                    Text(
                                        text = "Voice Status • ${currentSlide.durationSeconds}s",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        bars.forEach { amp ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height((amp * 38f).dp.coerceAtLeast(6.dp))
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(neonEmerald)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(activeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = currentSlide.caption.ifBlank { "Text slide" },
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                    }

                    // Emoji/Sticker bar if opened on image slide
                    if (showEmojiStickerTray && currentSlide.statusType == "IMAGE") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            emojiStickers.forEach { em ->
                                Surface(
                                    color = Color.Black.copy(alpha = 0.55f),
                                    shape = CircleShape,
                                    modifier = Modifier.clickable {
                                        val cur = photoStates[currentSlide.localId] ?: PhotoEditState()
                                        photoStates[currentSlide.localId] = cur.copy(
                                            stickers = cur.stickers + StickerOverlayData(em)
                                        )
                                        showEmojiStickerTray = false
                                    }
                                ) {
                                    Text(em, fontSize = 22.sp, modifier = Modifier.padding(8.dp))
                                }
                            }
                        }
                    }

                    // Multi-slide strip
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        slides.forEachIndexed { idx, s ->
                            val selected = idx == activeIndex
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF181E1B))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) neonEmerald else Color.White.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { activeIndex = idx },
                                contentAlignment = Alignment.Center
                            ) {
                                val thumb = remember(s.bitmapBase64, s.videoThumbnailBase64) {
                                    QrCodeHelper.decodeBase64ToBitmap(s.bitmapBase64 ?: s.videoThumbnailBase64)
                                }
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Slide ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (s.statusType == "VOICE") Icons.Filled.Mic else Icons.Filled.TextFields,
                                        contentDescription = null,
                                        tint = neonEmerald,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .clickable {
                                            photoStates.remove(s.localId)
                                            slides.removeAt(idx)
                                            if (slides.isEmpty()) activeIndex = 0
                                            else activeIndex = activeIndex.coerceIn(0, slides.lastIndex)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Close, "Remove slide", tint = Color.White, modifier = Modifier.size(11.dp))
                                }
                            }
                        }

                        // Quick "+ Add Slide" buttons
                        Surface(
                            color = Color(0xFF161D19),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, neonEmerald.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .height(54.dp)
                                .clickable {
                                    multiMediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Add, null, tint = neonEmerald, modifier = Modifier.size(18.dp))
                                Text("Add Slide", color = neonEmerald, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = currentSlide.caption,
                        onValueChange = { updated ->
                            if (updated.length <= 500) {
                                slides[activeIndex] = currentSlide.copy(caption = updated)
                            }
                        },
                        placeholder = { Text("Add a caption...", color = Color.White.copy(alpha = 0.6f)) },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = neonEmerald,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.45f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("status_caption_input")
                    )
                }
            }

            // Bottom Action Bar: Privacy pill + Share Status button
            if (slides.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.clickable(onClick = onOpenStatusPrivacy)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Lock, null, tint = neonEmerald, modifier = Modifier.size(15.dp))
                            Text(privacyLabel, color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                val finalized = slides.map { s ->
                                    if (s.statusType == "IMAGE") {
                                        val st = photoStates[s.localId]
                                        val rendered = withContext(Dispatchers.IO) {
                                            st?.rawBitmap?.let { raw ->
                                                val rot = StatusMediaHelper.rotateBitmap(raw, s.rotationDegrees)
                                                val cropped = StatusMediaHelper.cropBitmapAspect(rot, s.cropRatioLabel)
                                                StatusMediaHelper.renderEditedPhotoToBase64(
                                                    baseBitmap = cropped,
                                                    strokes = st.strokes,
                                                    textOverlays = st.textOverlays,
                                                    stickers = st.stickers
                                                )
                                            }
                                        }
                                        s.copy(bitmapBase64 = rendered ?: s.bitmapBase64)
                                    } else s
                                }
                                viewModel.publishStatusSlides(context, finalized) {
                                    onBack()
                                }
                            }
                        },
                        enabled = !uploadProgress.isUploading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = neonEmerald,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("share_status_button")
                    ) {
                        if (uploadProgress.isUploading) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Sharing...", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Share Status (${slides.size})", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showCameraDialog) {
        StatusCameraCaptureDialog(
            initialVideoMode = cameraStartVideo,
            onDismiss = { showCameraDialog = false },
            onCaptured = { uri, isVideo ->
                showCameraDialog = false
                addMediaUriSlide(uri, forceVideo = isVideo)
            }
        )
    }

    if (showOverlayInput && currentSlide != null) {
        val textColors = listOf("#FFFFFF", "#00E676", "#FFD740", "#FF5252", "#40C4FF")
        AlertDialog(
            onDismissRequest = { showOverlayInput = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Add Text Overlay", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = overlayTextDraft,
                        onValueChange = { if (it.length <= 60) overlayTextDraft = it },
                        label = { Text("Overlay text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        textColors.forEach { hex ->
                            val c = Color(android.graphics.Color.parseColor(hex))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (overlayColorHex == hex) 2.5.dp else 1.dp,
                                        color = neonEmerald,
                                        shape = CircleShape
                                    )
                                    .clickable { overlayColorHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (overlayTextDraft.isNotBlank()) {
                            val cur = photoStates[currentSlide.localId] ?: PhotoEditState()
                            val cInt = android.graphics.Color.parseColor(overlayColorHex)
                            photoStates[currentSlide.localId] = cur.copy(
                                textOverlays = cur.textOverlays + TextOverlayData(overlayTextDraft.trim(), cInt)
                            )
                        }
                        overlayTextDraft = ""
                        showOverlayInput = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = neonEmerald, contentColor = Color.Black)
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayInput = false }) { Text("Cancel") }
            }
        )
    }

    if (showPreviewModal && currentSlide != null) {
        Dialog(
            onDismissRequest = { showPreviewModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(activeBg)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                IconButton(
                    onClick = { showPreviewModal = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Filled.Close, "Close preview", tint = Color.White)
                }
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val previewBmp = remember(currentSlide.localId, currentPhotoState, currentSlide.rotationDegrees, currentSlide.cropRatioLabel) {
                        currentPhotoState?.rawBitmap?.let { raw ->
                            val rot = StatusMediaHelper.rotateBitmap(raw, currentSlide.rotationDegrees)
                            StatusMediaHelper.cropBitmapAspect(rot, currentSlide.cropRatioLabel)
                        } ?: QrCodeHelper.decodeBase64ToBitmap(currentSlide.bitmapBase64 ?: currentSlide.videoThumbnailBase64)
                    }
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Status preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                    }
                    if (currentSlide.caption.isNotBlank()) {
                        Text(
                            text = currentSlide.caption,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorOptionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xFF121614),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
            .height(106.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, title, tint = accent, modifier = Modifier.size(21.dp))
            }
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, color = Color(0xFFA0ABA5), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
