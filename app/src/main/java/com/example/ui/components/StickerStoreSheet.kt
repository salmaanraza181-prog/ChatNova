package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.example.core.QrCodeHelper
import com.example.data.model.EmojiGifUserPrefs
import com.example.data.model.StickerItem
import com.example.data.model.StickerPack
import com.example.ui.theme.LocalChatNovaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun rememberGifImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .crossfade(true)
            .build()
    }
}

fun parseHexColorSafe(hex: String, fallback: Color): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerVisualTile(
    sticker: StickerItem,
    size: Dp = 84.dp,
    isFavorite: Boolean = false,
    showFavoriteBadge: Boolean = false,
    animate: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalChatNovaColors.current
    val accentColor = remember(sticker.accentHex, colors.accent) {
        parseHexColorSafe(sticker.accentHex, colors.accent)
    }

    val decodedBitmap by produceState<Bitmap?>(initialValue = null, key1 = sticker.imageBase64) {
        value = if (!sticker.imageBase64.isNullOrBlank()) {
            withContext(Dispatchers.Default) {
                QrCodeHelper.decodeBase64ToBitmap(sticker.imageBase64)
            }
        } else {
            null
        }
    }

    val pulseScale = if (sticker.animated && animate) {
        val transition = rememberInfiniteTransition(label = "sticker_pulse_${sticker.id}")
        val animatedScale by transition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )
        animatedScale
    } else {
        1f
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.24f),
                        colors.surfaceElevated.copy(alpha = 0.85f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = if (sticker.animated) 0.65f else 0.30f),
                shape = RoundedCornerShape(18.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (decodedBitmap != null) {
            Image(
                bitmap = decodedBitmap!!.asImageBitmap(),
                contentDescription = sticker.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .graphicsLayer(scaleX = pulseScale, scaleY = pulseScale)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = pulseScale, scaleY = pulseScale),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = sticker.emojiFallback,
                    fontSize = (size.value * 0.42f).sp
                )
                if (sticker.label.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = sticker.label,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        if (sticker.animated) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Animated sticker",
                    tint = Color.Black,
                    modifier = Modifier.size(10.dp)
                )
            }
        }

        if (showFavoriteBadge || isFavorite) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = if (isFavorite) "Favorite sticker" else "Star sticker",
                tint = if (isFavorite) Color(0xFFFFC847) else colors.textMuted,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerStoreBottomSheet(
    allPacks: List<StickerPack>,
    prefs: EmojiGifUserPrefs,
    onToggleInstall: (String) -> Unit,
    onCreateCustomPack: (title: String, description: String, stickers: List<StickerItem>, onDone: () -> Unit) -> Unit,
    onDeleteCustomPack: (String) -> Unit,
    onSelectSticker: (StickerItem) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    var showCreator by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Storefront, "Sticker Store", tint = colors.accent)
                    Column {
                        Text(
                            text = "ChatNova Sticker Store",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Download curated packs or create your own",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, "Close Store", tint = colors.textSecondary)
                }
            }

            Spacer(Modifier.height(10.dp))

            Surface(
                color = colors.accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCreator = true }
                    .testTag("open_custom_sticker_creator")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Add, "Create Pack", tint = colors.onAccent)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Create Custom Sticker Pack", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Text("Pick gallery photos, add labels & motion effects", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(allPacks, key = { it.id }) { pack ->
                    val installed = pack.id in prefs.downloadedPackIds
                    Surface(
                        color = colors.surfaceElevated,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.8.dp, if (installed) colors.accent.copy(alpha = 0.4f) else colors.divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(pack.title, color = colors.textPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        if (pack.animated) {
                                            Surface(
                                                color = colors.accent.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "ANIMATED",
                                                    color = colors.accent,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${pack.author} • ${pack.stickers.size} stickers",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                    if (pack.description.isNotBlank()) {
                                        Text(
                                            text = pack.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (!pack.builtIn) {
                                    IconButton(onClick = { onDeleteCustomPack(pack.id) }) {
                                        Icon(Icons.Filled.Delete, "Delete pack", tint = colors.danger)
                                    }
                                }

                                Button(
                                    onClick = { onToggleInstall(pack.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (installed) colors.surface else colors.accent,
                                        contentColor = if (installed) colors.accent else colors.onAccent
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("sticker_pack_install_${pack.id}")
                                ) {
                                    Icon(
                                        imageVector = if (installed) Icons.Filled.Check else Icons.Filled.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (installed) "Added" else "Get", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(pack.stickers, key = { it.id }) { sticker ->
                                    StickerVisualTile(
                                        sticker = sticker,
                                        size = 72.dp,
                                        isFavorite = sticker.id in prefs.favoriteStickerIds,
                                        onClick = {
                                            onSelectSticker(sticker)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreator) {
        CustomStickerPackCreatorDialog(
            onDismiss = { showCreator = false },
            onSave = { title, desc, stickers ->
                onCreateCustomPack(title, desc, stickers) {
                    showCreator = false
                }
            }
        )
    }
}

private data class DraftCustomSticker(
    val id: String,
    val base64: String,
    val label: String,
    val emojiFallback: String,
    val animated: Boolean
)

@Composable
fun CustomStickerPackCreatorDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, stickers: List<StickerItem>) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var animatedPack by remember { mutableStateOf(false) }
    val draftStickers = remember { mutableStateListOf<DraftCustomSticker>() }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            val b64 = QrCodeHelper.compressUriToBase64(context, uri, maxDim = 256, quality = 70)
            if (b64 != null && draftStickers.size < 12) {
                draftStickers.add(
                    DraftCustomSticker(
                        id = "cst_${UUID.randomUUID().toString().take(8)}",
                        base64 = b64,
                        label = "Sticker ${draftStickers.size + 1}",
                        emojiFallback = "✨",
                        animated = animatedPack
                    )
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        title = { Text("Create Custom Sticker Pack", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Pack Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Animated Motion Effect", color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = animatedPack, onCheckedChange = { animatedPack = it })
                }
                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Image, null, tint = colors.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Pick Images (${draftStickers.size}/12)", color = colors.accent)
                }

                if (draftStickers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        draftStickers.forEachIndexed { idx, draft ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                StickerVisualTile(
                                    sticker = StickerItem(
                                        id = draft.id,
                                        packId = "draft",
                                        label = draft.label,
                                        emojiFallback = draft.emojiFallback,
                                        imageBase64 = draft.base64,
                                        animated = animatedPack
                                    ),
                                    size = 64.dp,
                                    onClick = { draftStickers.removeAt(idx) }
                                )
                                Text("Tap to remove", fontSize = 9.sp, color = colors.textMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalItems = draftStickers.map { d ->
                        StickerItem(
                            id = d.id,
                            packId = "custom",
                            label = d.label,
                            emojiFallback = d.emojiFallback,
                            imageBase64 = d.base64,
                            accentHex = "#00E676",
                            animated = animatedPack
                        )
                    }
                    onSave(title.ifBlank { "My Sticker Pack" }, description, finalItems)
                },
                enabled = title.isNotBlank() && draftStickers.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text("Save Pack")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        }
    )
}
