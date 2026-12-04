package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.StatusDraftSlide
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel

private data class TextBgPreset(
    val label: String,
    val startHex: String,
    val endHex: String
)

@Composable
fun TextStatusEditorScreen(
    viewModel: ChatNovaViewModel,
    onOpenStatusPrivacy: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalChatNovaColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.statusUploadProgress.collectAsStateWithLifecycle()

    val bgPresets = remember {
        listOf(
            TextBgPreset("Emerald Night", "#0B3B24", "#04160D"),
            TextBgPreset("Neon Forest", "#0E693A", "#071E12"),
            TextBgPreset("Deep Ocean", "#0F2F52", "#071324"),
            TextBgPreset("Royal Violet", "#3B135E", "#19072B"),
            TextBgPreset("Sunset Ember", "#7A2021", "#24080C"),
            TextBgPreset("Midnight Gold", "#54410D", "#1A1303"),
            TextBgPreset("Charcoal Pure", "#181D1A", "#080B0A")
        )
    }
    val textColors = listOf("#FFFFFF", "#00E676", "#FFD54F", "#80D8FF", "#FF8A80", "#E0B3FF")
    val fontOptions = listOf("MODERN", "CLASSIC", "MONO", "HANDWRITTEN")
    val alignOptions = listOf("CENTER", "START", "END")
    val emojiTray = listOf("🔥", "❤️", "✨", "🚀", "💚", "🌙", "😂", "🎉", "🤲", "💎", "🎶", "🌟")
    val stickerTray = listOf("✨ Vibes", "🔥 Mood", "📍 Out & About", "🎧 Listening", "☕ Coffee Time", "🚀 Building")

    var text by remember { mutableStateOf("") }
    var bgIdx by remember { mutableIntStateOf(0) }
    var textColorIdx by remember { mutableIntStateOf(0) }
    var fontIdx by remember { mutableIntStateOf(0) }
    var alignIdx by remember { mutableIntStateOf(0) }
    var selectedSticker by remember { mutableStateOf<String?>(null) }
    var showEmojiStickerTray by remember { mutableStateOf(false) }

    val activeBg = bgPresets[bgIdx]
    val startColor = remember(activeBg) { Color(android.graphics.Color.parseColor(activeBg.startHex)) }
    val endColor = remember(activeBg) { Color(android.graphics.Color.parseColor(activeBg.endHex)) }
    val activeTextColor = remember(textColorIdx) { Color(android.graphics.Color.parseColor(textColors[textColorIdx])) }
    val activeFontKey = fontOptions[fontIdx]
    val activeAlignKey = alignOptions[alignIdx]

    val fontFamily = when (activeFontKey) {
        "CLASSIC" -> FontFamily.Serif
        "MONO" -> FontFamily.Monospace
        "HANDWRITTEN" -> FontFamily.Cursive
        else -> FontFamily.SansSerif
    }
    val textAlign = when (activeAlignKey) {
        "START" -> TextAlign.Start
        "END" -> TextAlign.End
        else -> TextAlign.Center
    }

    val privacyLabel = when (settings.statusPrivacyMode) {
        "MY_CONTACTS_EXCEPT" -> "My Contacts Except (${settings.statusExcludedUids.size})"
        "ONLY_SHARE_WITH" -> "Only Share With (${settings.statusIncludedUids.size})"
        else -> "My Contacts"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(startColor, endColor)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top controls toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                ) {
                    Icon(Icons.Filled.Close, "Close", tint = Color.White)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { showEmojiStickerTray = !showEmojiStickerTray },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (showEmojiStickerTray) Color(0xFF00E676) else Color.Black.copy(alpha = 0.35f))
                    ) {
                        Icon(
                            Icons.Filled.EmojiEmotions,
                            "Emojis and stickers",
                            tint = if (showEmojiStickerTray) Color.Black else Color.White
                        )
                    }
                    IconButton(
                        onClick = { fontIdx = (fontIdx + 1) % fontOptions.size },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                    ) {
                        Icon(Icons.Filled.TextFields, "Cycle font", tint = Color.White)
                    }
                    IconButton(
                        onClick = { alignIdx = (alignIdx + 1) % alignOptions.size },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                    ) {
                        Icon(
                            imageVector = when (activeAlignKey) {
                                "START" -> Icons.AutoMirrored.Filled.FormatAlignLeft
                                "END" -> Icons.AutoMirrored.Filled.FormatAlignRight
                                else -> Icons.Filled.FormatAlignCenter
                            },
                            contentDescription = "Cycle alignment",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { bgIdx = (bgIdx + 1) % bgPresets.size },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                    ) {
                        Icon(Icons.Filled.Palette, "Cycle background", tint = Color.White)
                    }
                }
            }

            // Live Center Preview & Input
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!selectedSticker.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .clickable { selectedSticker = null }
                            .padding(bottom = 14.dp)
                    ) {
                        Text(
                            text = "${selectedSticker}  ✕",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = "Type your status update...",
                            color = activeTextColor.copy(alpha = 0.48f),
                            fontSize = 28.sp,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            textAlign = textAlign,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { if (it.length <= 500) text = it },
                        textStyle = TextStyle(
                            color = activeTextColor,
                            fontSize = if (text.length > 140) 21.sp else 28.sp,
                            fontFamily = fontFamily,
                            fontWeight = if (activeFontKey == "MODERN") FontWeight.Bold else FontWeight.Medium,
                            fontStyle = if (activeFontKey == "CLASSIC") FontStyle.Italic else FontStyle.Normal,
                            textAlign = textAlign,
                            lineHeight = if (text.length > 140) 28.sp else 36.sp
                        ),
                        cursorBrush = SolidColor(Color(0xFF00E676)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("text_status_input")
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "${text.length} / 500 • $activeFontKey",
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            // Bottom palettes, optional emoji/sticker bar, privacy pill, and Share button
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AnimatedVisibility(visible = showEmojiStickerTray) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                emojiTray.forEach { emoji ->
                                    Text(
                                        text = emoji,
                                        fontSize = 24.sp,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                if (text.length + emoji.length <= 500) text += emoji
                                            }
                                            .padding(4.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                stickerTray.forEach { sticker ->
                                    Surface(
                                        color = if (selectedSticker == sticker) Color(0xFF00E676) else Color(0xFF1E2622),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                selectedSticker = if (selectedSticker == sticker) null else sticker
                                            }
                                    ) {
                                        Text(
                                            text = sticker,
                                            color = if (selectedSticker == sticker) Color.Black else Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Background gradient swatches + Text color swatches
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bgPresets.forEachIndexed { idx, preset ->
                        val c = Color(android.graphics.Color.parseColor(preset.startHex))
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (bgIdx == idx) 2.5.dp else 1.dp,
                                    color = if (bgIdx == idx) Color(0xFF00E676) else Color.White.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                                .clickable { bgIdx = idx }
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    textColors.forEachIndexed { idx, hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (textColorIdx == idx) 2.dp else 1.dp,
                                    color = if (textColorIdx == idx) Color.Black else Color.White.copy(alpha = 0.6f),
                                    shape = CircleShape
                                )
                                .clickable { textColorIdx = idx }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenStatusPrivacy)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Lock, null, tint = Color(0xFF00E676), modifier = Modifier.size(14.dp))
                            Text(
                                text = privacyLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val slide = StatusDraftSlide(
                                statusType = "TEXT",
                                caption = text.trim(),
                                backgroundColorHex = activeBg.startHex,
                                backgroundColorEndHex = activeBg.endHex,
                                textColorHex = textColors[textColorIdx],
                                fontStyle = activeFontKey,
                                textAlignment = activeAlignKey,
                                stickerTag = selectedSticker,
                                durationSeconds = 7
                            )
                            viewModel.publishStatusSlides(context, listOf(slide)) {
                                onBack()
                            }
                        },
                        enabled = (text.isNotBlank() || !selectedSticker.isNullOrBlank()) && !uploadProgress.isUploading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00E676),
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("text_status_publish_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share Status", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
