package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.QrCodeHelper
import com.example.data.model.EmojiEntry
import com.example.data.model.EmojiGifUserPrefs
import com.example.data.model.GifItem
import com.example.data.model.StickerItem
import com.example.data.model.StickerPack
import com.example.data.repository.EmojiGifStickerRepository
import com.example.ui.theme.LocalChatNovaColors

enum class KeyboardMediaTab {
    EMOJI, STICKERS, GIF, STORE, SETTINGS
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatEmojiMediaKeyboard(
    unicodeEmojis: List<EmojiEntry>,
    emojiPrefs: EmojiGifUserPrefs,
    allStickerPacks: List<StickerPack>,
    recentGifs: List<GifItem>,
    gifItems: List<GifItem>,
    gifLoading: Boolean,
    gifConfigRequired: Boolean,
    gifError: String?,
    reactionMode: Boolean = false,
    onEmojiSelected: (String) -> Unit,
    onBackspace: () -> Unit,
    onSwitchToSystemKeyboard: () -> Unit,
    onClearRecentEmojis: () -> Unit,
    onLoadGifs: (query: String, category: String) -> Unit,
    onGifSelected: (GifItem) -> Unit,
    onUploadGifBase64: (fileName: String, base64: String) -> Unit,
    onStickerSelected: (StickerItem) -> Unit,
    onToggleFavoriteSticker: (String) -> Unit,
    onOpenStickerStore: () -> Unit,
    onOpenCreateStickerPack: () -> Unit,
    onBanner: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    var activeTab by remember(reactionMode) { mutableStateOf(KeyboardMediaTab.EMOJI) }
    var searchQuery by remember(activeTab) { mutableStateOf("") }
    var selectedEmojiCategory by remember { mutableStateOf("ALL") }
    var selectedGifCategory by remember { mutableStateOf("Trending") }
    var selectedStickerSection by remember { mutableStateOf("INSTALLED") }
    var skinToneTarget by remember { mutableStateOf<EmojiEntry?>(null) }
    var stickerAnimationsEnabled by remember { mutableStateOf(true) }

    val gifImageLoader = rememberGifImageLoader()

    val gifFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val b64 = QrCodeHelper.readGifBytesToBase64(context, uri, maxBytes = 240_000)
            if (b64 != null) {
                onUploadGifBase64("animated.gif", b64)
            } else {
                onBanner("Selected GIF exceeds 240 KB inline upload limit or could not be read.")
            }
        }
    }

    LaunchedEffect(activeTab, selectedGifCategory, searchQuery) {
        if (activeTab == KeyboardMediaTab.GIF && selectedGifCategory != "Recent") {
            onLoadGifs(searchQuery, selectedGifCategory)
        }
    }

    Surface(
        color = colors.background,
        border = BorderStroke(0.8.dp, colors.divider),
        modifier = modifier
            .fillMaxWidth()
            .height(if (reactionMode) 330.dp else 356.dp)
            .testTag("chat_emoji_media_keyboard")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Icon Navigation Strip matching attached UI reference
            if (!reactionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TopKeyboardTabItem(
                        icon = Icons.Filled.EmojiEmotions,
                        contentDescription = "Emoji",
                        selected = activeTab == KeyboardMediaTab.EMOJI,
                        onClick = { activeTab = KeyboardMediaTab.EMOJI }
                    )
                    TopKeyboardTabItem(
                        icon = Icons.Filled.AutoAwesome,
                        contentDescription = "Stickers",
                        selected = activeTab == KeyboardMediaTab.STICKERS,
                        onClick = { activeTab = KeyboardMediaTab.STICKERS }
                    )
                    TopKeyboardTabItem(
                        icon = Icons.Filled.Gif,
                        contentDescription = "GIF",
                        selected = activeTab == KeyboardMediaTab.GIF,
                        onClick = { activeTab = KeyboardMediaTab.GIF }
                    )
                    TopKeyboardTabItem(
                        icon = Icons.Filled.Storefront,
                        contentDescription = "Sticker Store",
                        selected = activeTab == KeyboardMediaTab.STORE,
                        onClick = { onOpenStickerStore() }
                    )
                    TopKeyboardTabItem(
                        icon = Icons.Filled.Settings,
                        contentDescription = "Keyboard Settings",
                        selected = activeTab == KeyboardMediaTab.SETTINGS,
                        onClick = { activeTab = KeyboardMediaTab.SETTINGS }
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "React with any Emoji",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accent,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onSwitchToSystemKeyboard) {
                        Text("Close", color = colors.textSecondary)
                    }
                }
            }

            HorizontalDivider(color = colors.divider, thickness = 0.6.dp)

            if (activeTab != KeyboardMediaTab.SETTINGS) {
                // Instant Search Bar matching green outlined pill in reference
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Search, "Search", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("keyboard_search_input"),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = when (activeTab) {
                                            KeyboardMediaTab.GIF -> "Search GIFs (love, celebrate, laugh)..."
                                            KeyboardMediaTab.STICKERS -> "Search stickers..."
                                            else -> "Search emoji (love, laugh, sad, fire)..."
                                        },
                                        color = colors.textMuted,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                inner()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = colors.textSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { searchQuery = "" }
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                KeyboardMediaTab.EMOJI -> {
                    val categoryChips = remember {
                        listOf("ALL" to "All") + EmojiGifStickerRepository.EMOJI_CATEGORIES.map { (k, label) ->
                            val short = when (k) {
                                "FREQUENT" -> "Frequent"
                                "SMILEYS" -> "Smileys"
                                "PEOPLE" -> "People"
                                "ANIMALS" -> "Animals"
                                "FOOD" -> "Food"
                                "TRAVEL" -> "Travel"
                                "ACTIVITIES" -> "Activities"
                                "OBJECTS" -> "Objects"
                                "SYMBOLS" -> "Symbols"
                                "FLAGS" -> "Flags"
                                else -> label
                            }
                            k to short
                        }
                    }

                    // Scrollable Rounded Category Pills
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categoryChips, key = { it.first }) { (key, label) ->
                            val active = selectedEmojiCategory == key && searchQuery.isBlank()
                            Surface(
                                color = if (active) colors.accent else colors.surfaceElevated,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        searchQuery = ""
                                        selectedEmojiCategory = key
                                    }
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.onAccent else colors.textPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val emojiByChar = remember(unicodeEmojis) {
                        unicodeEmojis.associateBy { it.emoji }
                    }

                    val displayedEmojis = remember(unicodeEmojis, emojiPrefs.recentEmojis, searchQuery, selectedEmojiCategory) {
                        val q = searchQuery.trim().lowercase()
                        when {
                            q.isNotEmpty() -> unicodeEmojis.filter { entry ->
                                entry.name.lowercase().contains(q) ||
                                    entry.keywords.lowercase().contains(q) ||
                                    entry.category.lowercase().contains(q) ||
                                    entry.emoji.contains(q)
                            }
                            selectedEmojiCategory == "FREQUENT" -> {
                                emojiPrefs.recentEmojis.map { ch ->
                                    emojiByChar[ch] ?: EmojiEntry(ch, "Recent", "FREQUENT", "")
                                }
                            }
                            selectedEmojiCategory == "ALL" -> {
                                val recentEntries = emojiPrefs.recentEmojis.map { ch ->
                                    emojiByChar[ch] ?: EmojiEntry(ch, "Recent", "FREQUENT", "")
                                }
                                val recentSet = recentEntries.map { it.emoji }.toSet()
                                recentEntries + unicodeEmojis.filterNot { it.emoji in recentSet }
                            }
                            else -> unicodeEmojis.filter { it.category == selectedEmojiCategory }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (displayedEmojis.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (selectedEmojiCategory == "FREQUENT") {
                                        "No frequently used emojis yet — tap any emoji to build your favorites!"
                                    } else {
                                        "No matching emojis found."
                                    },
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(8),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(displayedEmojis, key = { "${selectedEmojiCategory}_${it.emoji}_${it.name}" }) { entry ->
                                    Box(
                                        modifier = Modifier
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .combinedClickable(
                                                onClick = { onEmojiSelected(entry.emoji) },
                                                onLongClick = {
                                                    if (entry.supportsSkinTone) {
                                                        skinToneTarget = entry
                                                    }
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = entry.emoji, fontSize = 26.sp)
                                    }
                                }
                            }
                        }

                        // Skin tone selector popup
                        skinToneTarget?.let { target ->
                            Surface(
                                color = colors.surfaceElevated,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, colors.accent),
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EmojiGifStickerRepository.SKIN_TONE_MODIFIERS.forEach { (mod, desc) ->
                                        val toned = EmojiGifStickerRepository.applySkinTone(target.emoji, mod)
                                        Text(
                                            text = toned,
                                            fontSize = 26.sp,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    onEmojiSelected(toned)
                                                    skinToneTarget = null
                                                }
                                                .padding(4.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { skinToneTarget = null },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, "Close tones", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Bottom WhatsApp-style category icon strip + ABC + Backspace
                    HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ABC",
                            color = colors.textSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onSwitchToSystemKeyboard)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("keyboard_abc_button")
                        )
                        val bottomIcons: List<Pair<String, ImageVector>> = listOf(
                            "FREQUENT" to Icons.Filled.AccessTime,
                            "SMILEYS" to Icons.Filled.EmojiEmotions,
                            "ANIMALS" to Icons.Filled.Pets,
                            "FOOD" to Icons.Filled.Fastfood,
                            "ACTIVITIES" to Icons.Filled.SportsSoccer,
                            "TRAVEL" to Icons.Filled.DirectionsCar,
                            "OBJECTS" to Icons.Filled.Lightbulb,
                            "SYMBOLS" to Icons.Filled.Category,
                            "FLAGS" to Icons.Filled.Flag
                        )
                        bottomIcons.forEach { (cat, icon) ->
                            val isCatActive = selectedEmojiCategory == cat
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCatActive) colors.accent.copy(alpha = 0.18f) else Color.Transparent)
                                    .clickable {
                                        searchQuery = ""
                                        selectedEmojiCategory = cat
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = cat,
                                    tint = if (isCatActive) colors.accent else colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onBackspace,
                            modifier = Modifier.size(34.dp).testTag("keyboard_backspace_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, "Backspace", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (!reactionMode) {
                        // Bottom quick pill row matching reference screenshot (GIF | Stickers)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = colors.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(0.8.dp, colors.accent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { activeTab = KeyboardMediaTab.GIF }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Gif, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("GIF", color = colors.textPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                color = colors.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(0.8.dp, colors.accent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { activeTab = KeyboardMediaTab.STICKERS }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Stickers", color = colors.textPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                KeyboardMediaTab.GIF -> {
                    val gifCats = remember { listOf("Recent") + EmojiGifStickerRepository.GIF_CATEGORIES }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        gifCats.forEach { cat ->
                            val selected = selectedGifCategory == cat
                            Surface(
                                color = if (selected) colors.accent else colors.surfaceElevated,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedGifCategory = cat }
                            ) {
                                Text(
                                    text = cat,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Surface(
                            color = colors.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(0.8.dp, colors.accent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { gifFilePicker.launch(arrayOf("image/gif")) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.UploadFile, null, tint = colors.accent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Upload .GIF", color = colors.accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val shownGifs = if (selectedGifCategory == "Recent") recentGifs else gifItems
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            selectedGifCategory == "Recent" && recentGifs.isEmpty() -> {
                                Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "No recently sent GIFs yet.",
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            gifLoading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(28.dp))
                                }
                            }
                            gifConfigRequired && selectedGifCategory != "Recent" -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "Live GIF Provider Not Configured",
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Configure GIF_BACKEND_URL (Cloud Function) or GIPHY_API_KEY in AI Studio Secrets for trending & search GIFs, or send a .gif file from your device.",
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = { gifFilePicker.launch(arrayOf("image/gif")) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                                    ) {
                                        Icon(Icons.Filled.UploadFile, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Pick .GIF from Device")
                                    }
                                }
                            }
                            gifError != null && selectedGifCategory != "Recent" -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(gifError, color = colors.danger, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(onClick = { onLoadGifs(searchQuery, selectedGifCategory) }) {
                                        Text("Retry", color = colors.accent)
                                    }
                                }
                            }
                            shownGifs.isEmpty() -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No GIFs found for \"$searchQuery\"", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            else -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(shownGifs, key = { it.id }) { gif ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(106.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(colors.surfaceElevated)
                                                .border(0.8.dp, colors.divider, RoundedCornerShape(14.dp))
                                                .clickable { onGifSelected(gif) }
                                        ) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(gif.previewUrl)
                                                    .crossfade(true)
                                                    .build(),
                                                imageLoader = gifImageLoader,
                                                contentDescription = gif.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.55f),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                            ) {
                                                Text(
                                                    text = "GIF",
                                                    color = colors.accent,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                KeyboardMediaTab.STICKERS -> {
                    val installedPacks = remember(allStickerPacks, emojiPrefs.downloadedPackIds) {
                        allStickerPacks.filter { it.id in emojiPrefs.downloadedPackIds }
                    }
                    val allStickersById = remember(allStickerPacks) {
                        allStickerPacks.flatMap { it.stickers }.associateBy { it.id }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tabs = buildList {
                            add("FAVORITES" to "Favorites")
                            add("RECENT" to "Recent")
                            add("INSTALLED" to "All Packs")
                            installedPacks.forEach { add(it.id to it.title) }
                        }
                        tabs.forEach { (key, label) ->
                            val selected = selectedStickerSection == key
                            Surface(
                                color = if (selected) colors.accent else colors.surfaceElevated,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedStickerSection = key }
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Surface(
                            color = colors.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(0.8.dp, colors.accent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenCreateStickerPack)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Add, null, tint = colors.accent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Create", color = colors.accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val filteredStickers = remember(
                        selectedStickerSection,
                        installedPacks,
                        emojiPrefs.favoriteStickerIds,
                        emojiPrefs.recentStickerIds,
                        searchQuery,
                        allStickersById
                    ) {
                        val base = when (selectedStickerSection) {
                            "FAVORITES" -> emojiPrefs.favoriteStickerIds.mapNotNull { allStickersById[it] }
                            "RECENT" -> emojiPrefs.recentStickerIds.mapNotNull { allStickersById[it] }
                            "INSTALLED" -> installedPacks.flatMap { it.stickers }
                            else -> installedPacks.firstOrNull { it.id == selectedStickerSection }?.stickers.orEmpty()
                        }
                        val q = searchQuery.trim().lowercase()
                        if (q.isEmpty()) base
                        else base.filter { it.label.lowercase().contains(q) || it.emojiFallback.contains(q) }
                    }

                    if (filteredStickers.isEmpty()) {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = when (selectedStickerSection) {
                                    "FAVORITES" -> "Long-press any sticker to add it to Favorites."
                                    "RECENT" -> "Recently sent stickers will appear here."
                                    else -> "No stickers in this pack yet."
                                },
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = onOpenStickerStore) {
                                Icon(Icons.Filled.Storefront, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Browse Sticker Store", color = colors.accent)
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            items(filteredStickers, key = { "${selectedStickerSection}_${it.id}" }) { sticker ->
                                StickerVisualTile(
                                    sticker = sticker,
                                    size = 78.dp,
                                    isFavorite = sticker.id in emojiPrefs.favoriteStickerIds,
                                    animate = stickerAnimationsEnabled,
                                    onClick = { onStickerSelected(sticker) },
                                    onLongClick = { onToggleFavoriteSticker(sticker.id) }
                                )
                            }
                        }
                    }
                }

                KeyboardMediaTab.SETTINGS -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Emoji & Sticker Preferences", style = MaterialTheme.typography.titleSmall, color = colors.accent, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Animate Stickers", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("Play bouncy motion effects on animated packs", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            Switch(checked = stickerAnimationsEnabled, onCheckedChange = { stickerAnimationsEnabled = it })
                        }
                        OutlinedButton(
                            onClick = onClearRecentEmojis,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.DeleteSweep, null, tint = colors.danger)
                            Spacer(Modifier.width(8.dp))
                            Text("Clear Recent Emoji History (${emojiPrefs.recentEmojis.size})", color = colors.danger)
                        }
                        Button(
                            onClick = onOpenStickerStore,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Storefront, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Manage Sticker Packs & Custom Packs")
                        }
                    }
                }

                KeyboardMediaTab.STORE -> Unit
            }
        }
    }
}

@Composable
private fun TopKeyboardTabItem(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) colors.accent else colors.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(26.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) colors.accent else Color.Transparent)
        )
    }
}
