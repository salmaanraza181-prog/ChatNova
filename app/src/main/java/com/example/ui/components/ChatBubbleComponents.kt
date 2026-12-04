package com.example.ui.components

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.ChatActivityResolver
import com.example.core.E2EECryptoManager
import com.example.core.MessageReceiptState
import com.example.core.QrCodeHelper
import com.example.core.VoiceAudioHelper
import com.example.data.model.ChatEvent
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPoll
import com.example.data.model.StickerItem
import com.example.ui.theme.ChatNovaColors
import com.example.ui.theme.LocalChatNovaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatDoodleBackdrop(modifier: Modifier = Modifier) {
    val colors = LocalChatNovaColors.current
    val strokeColor = if (colors.isDark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.045f)
    Canvas(modifier = modifier) {
        val step = 110f
        val cols = (size.width / step).toInt() + 2
        val rows = (size.height / step).toInt() + 2
        for (r in 0..rows) {
            for (c in 0..cols) {
                val x = c * step + if (r % 2 == 1) step * 0.45f else 0f
                val y = r * step
                when ((r + c) % 4) {
                    0 -> drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(x, y),
                        size = Size(34f, 24f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 2f)
                    )
                    1 -> drawCircle(
                        color = strokeColor,
                        radius = 12f,
                        center = Offset(x + 14f, y + 14f),
                        style = Stroke(width = 2f)
                    )
                    2 -> drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(x + 4f, y + 4f),
                        size = Size(22f, 28f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 2f)
                    )
                    else -> {
                        drawLine(strokeColor, Offset(x, y + 16f), Offset(x + 24f, y + 4f), strokeWidth = 2f)
                        drawLine(strokeColor, Offset(x + 24f, y + 4f), Offset(x + 16f, y + 26f), strokeWidth = 2f)
                        drawLine(strokeColor, Offset(x + 16f, y + 26f), Offset(x, y + 16f), strokeWidth = 2f)
                    }
                }
            }
        }
    }
}

@Composable
fun MessageReceiptTicks(
    message: ChatMessage,
    currentUserId: String,
    colors: ChatNovaColors,
    modifier: Modifier = Modifier
) {
    val receiptState = remember(
        message.memberUids,
        message.senderId,
        currentUserId,
        message.deliveredToUids,
        message.readByUids
    ) {
        ChatActivityResolver.resolveReceiptState(
            memberUids = message.memberUids,
            senderId = message.senderId,
            currentUserId = currentUserId,
            deliveredToUids = message.deliveredToUids,
            readByUids = message.readByUids
        )
    }

    when (receiptState) {
        MessageReceiptState.READ -> Icon(
            imageVector = Icons.Filled.DoneAll,
            contentDescription = "Seen",
            tint = colors.readTick,
            modifier = modifier.size(15.dp)
        )
        MessageReceiptState.DELIVERED -> Icon(
            imageVector = Icons.Filled.DoneAll,
            contentDescription = "Delivered",
            tint = colors.tickPending,
            modifier = modifier.size(15.dp)
        )
        MessageReceiptState.SENT -> Icon(
            imageVector = Icons.Filled.Done,
            contentDescription = "Sent",
            tint = colors.tickPending,
            modifier = modifier.size(14.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatNovaMessageBubble(
    message: ChatMessage,
    decodedText: String,
    currentUserId: String,
    isMine: Boolean,
    outgoingColor: Color,
    isGroup: Boolean,
    senderPhotoBase64: String?,
    senderHue: Long,
    viewOnceRevealed: Boolean,
    isPinnedMessage: Boolean = false,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    isPlayingVoice: Boolean,
    voiceProgress: Float,
    playbackSpeed: Float,
    onSelectToggle: () -> Unit = {},
    onLongPressWithBounds: (Rect) -> Unit,
    onRevealViewOnce: () -> Unit,
    onPlayVoice: (String) -> Unit,
    onCycleSpeed: () -> Unit,
    onForward: () -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenLocation: (Double, Double) -> Unit,
    onReactionSummaryClick: () -> Unit = {},
    onDocumentError: (String) -> Unit = {},
    decryptionOutcome: E2EECryptoManager.DecryptionOutcome? = null,
    onRetryDecryption: () -> Unit = {},
    onOpenKeySync: () -> Unit = {}
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gifImageLoader = rememberGifImageLoader()

    var bubbleBounds by remember { mutableStateOf(Rect.Zero) }

    val successOutcome = decryptionOutcome as? E2EECryptoManager.DecryptionOutcome.Success
    val errorOutcome = decryptionOutcome as? E2EECryptoManager.DecryptionOutcome.Error
    val effectiveMediaBase64 = successOutcome?.mediaBase64 ?: message.mediaBase64
    val effectiveReplyPreview = successOutcome?.replyToPreview ?: message.replyToPreview
    val effectiveAttachmentName = successOutcome?.attachmentName ?: message.attachmentName
    val effectiveAttachmentMime = successOutcome?.attachmentMimeType ?: message.attachmentMimeType

    val bubbleBg = if (isMine) outgoingColor else colors.incomingBubble
    val borderStroke = if (isMine) BorderStroke(0.8.dp, colors.accent.copy(alpha = 0.28f)) else null
    val alignment = if (isMine) Alignment.End else Alignment.Start
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine) 18.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 18.dp
    )

    val alreadyOpenedPreviously = message.viewOnce && !isMine && (currentUserId in message.viewedByUids) && !viewOnceRevealed

    val handleClick: () -> Unit = {
        if (selectionMode) {
            onSelectToggle()
        }
    }
    val handleLongClick: () -> Unit = {
        if (selectionMode) {
            onSelectToggle()
        } else {
            onLongPressWithBounds(bubbleBounds)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accent.copy(alpha = 0.16f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                } else {
                    Modifier
                }
            ),
        horizontalAlignment = alignment
    ) {
        when {
            errorOutcome != null && !message.deletedForEveryone -> {
                Surface(
                    color = bubbleBg,
                    shape = shape,
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .widthIn(min = 180.dp, max = 315.dp)
                        .onGloballyPositioned { bubbleBounds = it.boundsInRoot() }
                        .combinedClickable(onClick = handleClick, onLongClick = handleLongClick)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!isMine && isGroup) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = errorOutcome.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = colors.accent.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable(onClick = onRetryDecryption)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, "Retry decryption", tint = colors.accent, modifier = Modifier.size(14.dp))
                                    Text("Retry", style = MaterialTheme.typography.labelSmall, color = colors.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (errorOutcome.reason == E2EECryptoManager.DecryptionErrorReason.KEY_SYNC_REQUIRED ||
                                errorOutcome.reason == E2EECryptoManager.DecryptionErrorReason.KEY_NOT_ON_DEVICE
                            ) {
                                Surface(
                                    color = colors.surfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.clickable(onClick = onOpenKeySync)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Key, "Sync keys", tint = colors.textPrimary, modifier = Modifier.size(14.dp))
                                        Text("Sync Keys", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = formatMessageTime(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                            if (isMine) {
                                MessageReceiptTicks(message = message, currentUserId = currentUserId, colors = colors)
                            }
                        }
                    }
                }
            }

            (message.messageType == "IMAGE" || message.messageType == "AI_STICKER") &&
                !message.deletedForEveryone &&
                !(message.viewOnce && !viewOnceRevealed) &&
                !alreadyOpenedPreviously &&
                !effectiveMediaBase64.isNullOrBlank() -> {
                val bmp by produceState<Bitmap?>(initialValue = null, key1 = effectiveMediaBase64) {
                    value = withContext(Dispatchers.Default) {
                        QrCodeHelper.decodeBase64ToBitmap(effectiveMediaBase64)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isMine) {
                        ForwardCircleButton(onClick = onForward)
                    }
                    Surface(
                        color = bubbleBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (isMine) colors.accent.copy(alpha = 0.45f) else colors.divider),
                        modifier = Modifier
                            .widthIn(max = 265.dp)
                            .onGloballyPositioned { bubbleBounds = it.boundsInRoot() }
                            .combinedClickable(
                                onClick = {
                                    if (selectionMode) onSelectToggle() else onOpenImage(effectiveMediaBase64)
                                },
                                onLongClick = handleLongClick
                            )
                    ) {
                        Box(modifier = Modifier.padding(4.dp)) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp!!.asImageBitmap(),
                                    contentDescription = decodedText,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(175.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(175.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(colors.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                }
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = formatMessageTime(message.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontSize = 10.sp
                                    )
                                    if (isMine) {
                                        MessageReceiptTicks(message = message, currentUserId = currentUserId, colors = colors)
                                    }
                                }
                            }
                        }
                    }
                    if (!isMine) {
                        ForwardCircleButton(onClick = onForward)
                    }
                }
            }

            message.messageType == "GIF" && !message.deletedForEveryone -> {
                val gifBytes = remember(effectiveMediaBase64) {
                    effectiveMediaBase64?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
                }
                val gifSource: Any? = message.mediaUrl?.takeIf { it.isNotBlank() } ?: gifBytes
                Surface(
                    color = bubbleBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isMine) colors.accent.copy(alpha = 0.45f) else colors.divider),
                    modifier = Modifier
                        .widthIn(min = 180.dp, max = 250.dp)
                        .onGloballyPositioned { bubbleBounds = it.boundsInRoot() }
                        .combinedClickable(onClick = handleClick, onLongClick = handleLongClick)
                ) {
                    Box(modifier = Modifier.padding(4.dp)) {
                        if (gifSource != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(gifSource)
                                    .crossfade(true)
                                    .build(),
                                imageLoader = gifImageLoader,
                                contentDescription = decodedText,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(165.dp)
                                    .clip(RoundedCornerShape(13.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(colors.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("GIF", color = colors.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        ) {
                            Text(
                                text = "GIF",
                                color = colors.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = formatMessageTime(message.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontSize = 10.sp
                                )
                                if (isMine) {
                                    MessageReceiptTicks(message = message, currentUserId = currentUserId, colors = colors)
                                }
                            }
                        }
                    }
                }
            }

            message.messageType == "STICKER" && !message.deletedForEveryone -> {
                val parts = remember(decodedText) { decodedText.split('|') }
                val stickerModel = remember(message.id, decodedText, effectiveMediaBase64, message.mediaUrl, effectiveAttachmentName) {
                    StickerItem(
                        id = effectiveAttachmentName ?: message.id,
                        packId = "chat",
                        emojiFallback = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "✨",
                        label = parts.getOrNull(1).orEmpty(),
                        accentHex = parts.getOrNull(2)?.takeIf { it.startsWith("#") } ?: "#00E676",
                        animated = parts.getOrNull(3) == "1",
                        imageBase64 = effectiveMediaBase64,
                        imageUrl = message.mediaUrl
                    )
                }
                Column(
                    horizontalAlignment = alignment,
                    modifier = Modifier
                        .onGloballyPositioned { bubbleBounds = it.boundsInRoot() }
                        .combinedClickable(onClick = handleClick, onLongClick = handleLongClick)
                ) {
                    if (!isMine && isGroup) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 2.dp, start = 4.dp)
                        )
                    }
                    StickerVisualTile(
                        sticker = stickerModel,
                        size = 132.dp,
                        onClick = handleClick,
                        onLongClick = handleLongClick
                    )
                    Spacer(Modifier.height(3.dp))
                    Surface(
                        color = colors.surfaceElevated.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = formatMessageTime(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                                fontSize = 10.sp
                            )
                            if (isMine) {
                                MessageReceiptTicks(message = message, currentUserId = currentUserId, colors = colors)
                            }
                        }
                    }
                }
            }

            else -> {
                Surface(
                    color = bubbleBg,
                    shape = shape,
                    border = borderStroke,
                    modifier = Modifier
                        .widthIn(min = 96.dp, max = 315.dp)
                        .onGloballyPositioned { bubbleBounds = it.boundsInRoot() }
                        .combinedClickable(onClick = handleClick, onLongClick = handleLongClick)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        if (!isMine && isGroup) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(2.dp))
                        }

                        if (!effectiveReplyPreview.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.25f))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.width(3.dp).height(20.dp).background(colors.accent))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = effectiveReplyPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                        }

                        when {
                            message.deletedForEveryone -> {
                                Text(
                                    text = "This message was deleted",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                    color = colors.textMuted
                                )
                            }
                            alreadyOpenedPreviously -> {
                                Row(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.VisibilityOff, "Opened", tint = colors.textMuted)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "View-once photo opened",
                                        color = colors.textMuted,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic)
                                    )
                                }
                            }
                            message.viewOnce && !viewOnceRevealed -> {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = {
                                            if (selectionMode) onSelectToggle() else onRevealViewOnce()
                                        })
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.VisibilityOff, "View once", tint = colors.accent)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Tap to view self-destructing photo", color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            message.messageType == "VOICE_NOTE" && !effectiveMediaBase64.isNullOrBlank() -> {
                                val bars = remember(message.id, effectiveMediaBase64) {
                                    VoiceAudioHelper.sampleWaveform(effectiveMediaBase64, barCount = 26)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (selectionMode) onSelectToggle() else onPlayVoice(effectiveMediaBase64)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingVoice) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = "Play voice note",
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(26.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            bars.forEachIndexed { idx, amp ->
                                                val frac = idx.toFloat() / bars.size.toFloat()
                                                val filled = if (isPlayingVoice) frac <= voiceProgress else idx < 11
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height((amp * 24f).dp.coerceAtLeast(4.dp))
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(
                                                            if (filled) colors.accent else colors.textMuted.copy(alpha = 0.45f)
                                                        )
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = effectiveAttachmentName ?: "0:08",
                                                    color = colors.textSecondary,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                if (isPlayingVoice) {
                                                    Surface(
                                                        color = Color.Black.copy(alpha = 0.35f),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable(onClick = onCycleSpeed)
                                                    ) {
                                                        val speedStr = when (playbackSpeed) {
                                                            1.5f -> "1.5x"
                                                            2.0f -> "2x"
                                                            else -> "1x"
                                                        }
                                                        Text(
                                                            text = speedStr,
                                                            color = colors.accent,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = formatMessageTime(message.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textMuted
                                                )
                                                if (isMine) {
                                                    MessageReceiptTicks(message = message, currentUserId = currentUserId, colors = colors)
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(modifier = Modifier.size(40.dp)) {
                                        ChatNovaAvatar(
                                            name = message.senderName,
                                            photoBase64 = senderPhotoBase64,
                                            hue = senderHue,
                                            size = 40.dp
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .offset(x = (-3).dp, y = 2.dp)
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(bubbleBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Mic,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            message.messageType == "DOCUMENT" -> {
                                val docTitle = effectiveAttachmentName?.takeIf { it.isNotBlank() }
                                    ?: decodedText.removePrefix("Shared document: ").ifBlank { "Document" }
                                val ext = docTitle.substringAfterLast('.', "FILE").uppercase().take(4)
                                val cachedFile = remember(message.id, docTitle) {
                                    QrCodeHelper.getCachedDocumentFile(context, message.id, docTitle)
                                }
                                var isDownloaded by remember(message.id, docTitle) {
                                    mutableStateOf(cachedFile.exists() && cachedFile.length() > 0L)
                                }
                                var downloadProgress by remember(message.id) { mutableStateOf<Float?>(null) }
                                val sizeLabel = remember(message.attachmentSizeBytes) {
                                    QrCodeHelper.formatFileSize(message.attachmentSizeBytes)
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (selectionMode) {
                                                onSelectToggle()
                                            } else if (isDownloaded && cachedFile.exists()) {
                                                val opened = QrCodeHelper.openCachedDocument(context, cachedFile, effectiveAttachmentMime)
                                                if (!opened) onDocumentError("No viewer app installed for $docTitle")
                                            } else if (downloadProgress == null) {
                                                scope.launch {
                                                    downloadProgress = 0.04f
                                                    val res = QrCodeHelper.downloadOrCacheDocumentWithProgress(
                                                        context = context,
                                                        messageId = message.id,
                                                        fileName = docTitle,
                                                        mediaBase64 = effectiveMediaBase64,
                                                        mediaUrl = message.mediaUrl,
                                                        onProgress = { prog -> downloadProgress = prog }
                                                    )
                                                    downloadProgress = null
                                                    res.onSuccess { file ->
                                                        isDownloaded = true
                                                        val opened = QrCodeHelper.openCachedDocument(context, file, effectiveAttachmentMime)
                                                        if (!opened) onDocumentError("Downloaded to cache, but no viewer found for $docTitle")
                                                    }.onFailure { err ->
                                                        onDocumentError(err.localizedMessage ?: "Failed to download document")
                                                    }
                                                }
                                            }
                                        }
                                        .padding(vertical = 2.dp)
                                        .testTag("doc_bubble_${message.id}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (ext == "PDF") Color(0xFFE53935) else colors.accent.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = ext,
                                            color = if (ext == "PDF") Color.White else colors.accent,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = docTitle,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val prog = downloadProgress
                                        Text(
                                            text = when {
                                                prog != null -> "Downloading ${(prog * 100).toInt()}% • $sizeLabel"
                                                isDownloaded -> "$sizeLabel • Tap to open"
                                                else -> "$sizeLabel • Tap to download"
                                            },
                                            color = if (prog != null || isDownloaded) colors.accent else colors.textSecondary,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.2.dp,
                                                color = if (isDownloaded || downloadProgress != null) colors.accent else Color.White.copy(alpha = 0.65f),
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val prog = downloadProgress
                                        when {
                                            prog != null -> {
                                                CircularProgressIndicator(
                                                    progress = { prog },
                                                    color = colors.accent,
                                                    trackColor = colors.surface,
                                                    strokeWidth = 2.5.dp,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                                Text(
                                                    text = "${(prog * 100).toInt()}",
                                                    color = colors.textPrimary,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            isDownloaded -> {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                    contentDescription = "Open document",
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            else -> {
                                                Icon(
                                                    imageVector = Icons.Filled.ArrowDownward,
                                                    contentDescription = "Download document",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            message.messageType == "LOCATION" && message.latitude != null && message.longitude != null -> {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (selectionMode) onSelectToggle() else onOpenLocation(message.latitude, message.longitude)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.LocationOn, "Location", tint = colors.accent)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("Shared Location", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "%.4f, %.4f (Tap to open map)".format(message.latitude, message.longitude),
                                            color = colors.textSecondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                            else -> {
                                Text(
                                    text = decodedText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary
                                )
                            }
                        }

                        if (message.messageType != "VOICE_NOTE" || message.deletedForEveryone) {
                            Spacer(Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.align(Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isPinnedMessage) {
                                    Icon(Icons.Filled.PushPin, "Pinned", tint = colors.accent, modifier = Modifier.size(11.dp))
                                }
                                if (currentUserId in message.starredByUids) {
                                    Icon(Icons.Filled.Star, "Starred", tint = colors.warning, modifier = Modifier.size(11.dp))
                                }
                                if (message.expiresAtEpochMs != null) {
                                    Icon(Icons.Filled.Timer, "Disappearing", tint = colors.accent, modifier = Modifier.size(11.dp))
                                }
                                if (message.edited) {
                                    Text("edited", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                                }
                                Text(
                                    text = formatMessageTime(message.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                if (isMine) {
                                    MessageReceiptTicks(message = message, currentUserId = currentUserId, colors = colors)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (message.reactionsList.isNotEmpty()) {
            val myEmoji = remember(message.reactionsList, currentUserId) {
                message.reactionsList.firstOrNull { it.startsWith("$currentUserId:") }?.substringAfter(':', "")
            }
            val grouped = remember(message.reactionsList) {
                message.reactionsList
                    .mapNotNull { it.substringAfter(':', "").takeIf { e -> e.isNotBlank() } }
                    .groupingBy { it }
                    .eachCount()
            }
            Row(
                modifier = Modifier
                    .padding(top = 3.dp, start = 6.dp, end = 6.dp)
                    .clickable(onClick = onReactionSummaryClick),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                grouped.forEach { (emoji, count) ->
                    val isMineEmoji = myEmoji == emoji
                    Surface(
                        color = if (isMineEmoji) colors.accent.copy(alpha = 0.22f) else colors.surfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isMineEmoji) 1.dp else 0.5.dp,
                            color = if (isMineEmoji) colors.accent else colors.divider
                        )
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            fontSize = 12.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForwardCircleButton(onClick: () -> Unit) {
    val colors = LocalChatNovaColors.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(colors.surfaceElevated)
            .border(1.dp, colors.divider, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Forward,
            contentDescription = "Forward",
            tint = colors.textPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun ChatPollCard(poll: ChatPoll, uid: String, onVote: (Int) -> Unit) {
    val colors = LocalChatNovaColors.current
    val myVote = poll.voteEntries.firstOrNull { it.startsWith("$uid:") }?.substringAfter(':')?.toIntOrNull()
    val totalVotes = poll.voteEntries.size.coerceAtLeast(1)

    Surface(
        color = colors.surfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Poll, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(poll.question, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, fontWeight = FontWeight.Bold)
            }
            poll.options.forEachIndexed { idx, opt ->
                val votesForOpt = poll.voteEntries.count { it.endsWith(":$idx") }
                val progress = votesForOpt.toFloat() / totalVotes.toFloat()
                val selected = myVote == idx
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onVote(idx) }
                        .padding(vertical = 4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selected) Icon(Icons.Filled.Check, null, tint = colors.accent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(opt, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                        }
                        Text("$votesForOpt", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                    Spacer(Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (selected) colors.accent else colors.textMuted,
                        trackColor = colors.surface
                    )
                }
            }
        }
    }
}

@Composable
fun ChatEventCard(event: ChatEvent, uid: String, onToggleRsvp: () -> Unit) {
    val colors = LocalChatNovaColors.current
    val going = uid in event.attendeeUids
    val dateStr = remember(event.eventTimeEpochMs) {
        SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date(event.eventTimeEpochMs))
    }
    Surface(
        color = colors.surfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Event, null, tint = colors.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(event.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                Text("$dateStr • ${event.location.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text("${event.attendeeUids.size} going", style = MaterialTheme.typography.labelSmall, color = colors.accent)
            }
            Button(
                onClick = onToggleRsvp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (going) colors.surface else colors.accent,
                    contentColor = if (going) colors.accent else colors.onAccent
                ),
                shape = RoundedCornerShape(12.dp)
            ) { Text(if (going) "Going" else "RSVP") }
        }
    }
}

@Composable
fun ChatActionSheetRow(icon: ImageVector, label: String, tint: Color? = null, onClick: () -> Unit) {
    val colors = LocalChatNovaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = tint ?: colors.textPrimary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint ?: colors.textPrimary)
    }
}

@Composable
fun ChatAttachGridItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = LocalChatNovaColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = colors.accent)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
    }
}
