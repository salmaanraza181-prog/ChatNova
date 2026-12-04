package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.StatusMediaHelper
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.ChatNovaBrandHeader
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SkeletonChatRow
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.AuthorStatusGroup
import com.example.ui.viewmodel.ChatNovaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusMainTab(
    viewModel: ChatNovaViewModel,
    onOpenStatusCreator: () -> Unit,
    onOpenTextStatusEditor: () -> Unit,
    onOpenStatusViewer: (String) -> Unit,
    onOpenStatusPrivacy: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenPeerProfile: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val authorGroups by viewModel.statusAuthorGroups.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.statusUploadProgress.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showTopOverflow by remember { mutableStateOf(false) }
    var mutedExpanded by remember { mutableStateOf(false) }
    var showMyStatusesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.cleanupExpiredStatuses()
    }

    val allStatuses = (statusesState as? UiState.Success)?.data ?: emptyList()
    val myStatuses = remember(allStatuses, viewModel.currentUserId) {
        allStatuses.filter { it.userId == viewModel.currentUserId }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    val filteredGroups = remember(authorGroups, searchQuery) {
        if (searchQuery.isBlank()) authorGroups
        else authorGroups.filter { it.authorName.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val recentGroups = remember(filteredGroups) {
        filteredGroups.filter { !it.isMuted && it.hasUnseen }
    }
    val viewedGroups = remember(filteredGroups) {
        filteredGroups.filter { !it.isMuted && !it.hasUnseen }
    }
    val mutedGroups = remember(filteredGroups) {
        filteredGroups.filter { it.isMuted }
    }

    val deepStatusBg = if (colors.isDark) Color(0xFF080B0A) else colors.background
    val cardSurface = if (colors.isDark) Color(0xFF121614) else colors.surface
    val neonEmerald = if (colors.isDark) Color(0xFF00E676) else colors.accent

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(deepStatusBg)
    ) {
        // Subtle emerald aurora wave backdrop matching the ChatNova Status reference
        if (colors.isDark) {
            StatusAuroraWaveBackdrop(
                accent = neonEmerald,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Brand Bar: ChatNova logo + Search + 3-dot Overflow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ChatNovaBrandHeader(logoSize = 30.dp, fontSizeSp = 22f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        modifier = Modifier.testTag("status_search_button")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Search updates",
                            tint = colors.textPrimary
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showTopOverflow = true },
                            modifier = Modifier.testTag("status_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Status menu",
                                tint = colors.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = showTopOverflow,
                            onDismissRequest = { showTopOverflow = false },
                            containerColor = colors.surfaceElevated
                        ) {
                            DropdownMenuItem(
                                text = { Text("Status Privacy", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Filled.Lock, null, tint = neonEmerald) },
                                onClick = { showTopOverflow = false; onOpenStatusPrivacy() }
                            )
                            DropdownMenuItem(
                                text = { Text("Create Media Status", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Filled.CameraAlt, null, tint = neonEmerald) },
                                onClick = { showTopOverflow = false; onOpenStatusCreator() }
                            )
                            DropdownMenuItem(
                                text = { Text("Create Text Status", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Filled.Edit, null, tint = neonEmerald) },
                                onClick = { showTopOverflow = false; onOpenTextStatusEditor() }
                            )
                            DropdownMenuItem(
                                text = { Text("Settings", color = colors.textPrimary) },
                                leadingIcon = { Icon(Icons.Filled.Settings, null, tint = colors.textSecondary) },
                                onClick = { showTopOverflow = false; onOpenSettings() }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search contacts' updates...", color = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = neonEmerald,
                        unfocusedBorderColor = colors.divider,
                        focusedContainerColor = cardSurface,
                        unfocusedContainerColor = cardSurface,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("status_search_input")
                )
            }

            // Subheader: "Updates" + Camera & Pencil circular neon buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Updates",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color = Color(0xFF102018),
                        shape = CircleShape,
                        border = BorderStroke(1.3.dp, neonEmerald.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenStatusCreator)
                            .testTag("status_header_camera_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Create photo or video status",
                                tint = neonEmerald,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF121815),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, neonEmerald.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenTextStatusEditor)
                            .testTag("status_header_text_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Create text status",
                                tint = neonEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // My Status rounded card
                item(key = "my_status_card") {
                    MyStatusHeroCard(
                        displayName = myProfile?.displayName ?: "Me",
                        photoBase64 = myProfile?.photoBase64,
                        avatarHue = myProfile?.avatarHue ?: 145L,
                        myStatuses = myStatuses,
                        privacyMode = settings.statusPrivacyMode,
                        cardColor = cardSurface,
                        neonEmerald = neonEmerald,
                        onOpenCreator = onOpenStatusCreator,
                        onOpenMyViewer = {
                            if (myStatuses.isNotEmpty()) showMyStatusesSheet = true
                            else onOpenStatusCreator()
                        },
                        onOpenPrivacy = onOpenStatusPrivacy
                    )
                }

                // Inline upload progress or error retry banner
                if (uploadProgress.isUploading || !uploadProgress.errorMessage.isNullOrBlank()) {
                    item(key = "upload_progress_card") {
                        Surface(
                            color = cardSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (uploadProgress.errorMessage != null) colors.danger.copy(alpha = 0.6f)
                                else neonEmerald.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (uploadProgress.isUploading) {
                                    Text(
                                        text = uploadProgress.statusLabel.ifBlank { "Uploading status..." },
                                        color = colors.textPrimary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { uploadProgress.progress.coerceIn(0.05f, 1f) },
                                        color = neonEmerald,
                                        trackColor = colors.divider,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = uploadProgress.errorMessage ?: "Upload failed",
                                            color = colors.danger,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { viewModel.retryStatusUpload(context) }) {
                                            Icon(Icons.Filled.Refresh, null, tint = neonEmerald, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Retry", color = neonEmerald)
                                        }
                                        IconButton(onClick = { viewModel.dismissStatusUploadError() }) {
                                            Icon(Icons.Filled.Close, "Dismiss", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                when (val st = statusesState) {
                    is UiState.Loading -> items(4) { SkeletonChatRow() }
                    is UiState.Error -> item {
                        EmptyStateCard(
                            icon = Icons.Filled.CameraAlt,
                            title = "Unable to load updates",
                            subtitle = st.message
                        )
                    }
                    is UiState.Success -> {
                        if (recentGroups.isEmpty() && viewedGroups.isEmpty() && mutedGroups.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.CameraAlt,
                                    title = if (searchQuery.isNotBlank()) "No matching contact updates" else "No contact updates yet",
                                    subtitle = "Only updates from your ChatNova contacts who shared with you appear here for 24 hours.",
                                    actionLabel = "Share Status",
                                    onAction = onOpenStatusCreator
                                )
                            }
                        } else {
                            if (recentGroups.isNotEmpty()) {
                                item(key = "header_recent") {
                                    StatusSectionDividerHeader(title = "Recent Updates")
                                }
                                items(recentGroups, key = { "recent_${it.authorUid}" }) { group ->
                                    ContactStatusRow(
                                        group = group,
                                        neonEmerald = neonEmerald,
                                        isViewedSection = false,
                                        onClick = {
                                            val firstUnseen = group.statuses.firstOrNull { !viewModel.isStatusSeen(it) }
                                                ?: group.statuses.first()
                                            onOpenStatusViewer(firstUnseen.id)
                                        },
                                        onMessageAuthor = {
                                            val peer = (usersState as? UiState.Success)?.data
                                                ?.firstOrNull { it.userId == group.authorUid }
                                                ?: com.example.data.model.UserProfile(
                                                    userId = group.authorUid,
                                                    displayName = group.authorName
                                                )
                                            viewModel.startDirectChat(peer, onOpenChat)
                                        },
                                        onToggleMute = { viewModel.toggleMuteStatusAuthor(group.authorUid, true) },
                                        onViewProfile = { onOpenPeerProfile(group.authorUid) }
                                    )
                                }
                            }

                            if (viewedGroups.isNotEmpty()) {
                                item(key = "header_viewed") {
                                    StatusSectionDividerHeader(title = "Viewed Updates")
                                }
                                items(viewedGroups, key = { "viewed_${it.authorUid}" }) { group ->
                                    ContactStatusRow(
                                        group = group,
                                        neonEmerald = neonEmerald,
                                        isViewedSection = true,
                                        onClick = { onOpenStatusViewer(group.statuses.first().id) },
                                        onMessageAuthor = {
                                            val peer = (usersState as? UiState.Success)?.data
                                                ?.firstOrNull { it.userId == group.authorUid }
                                                ?: com.example.data.model.UserProfile(
                                                    userId = group.authorUid,
                                                    displayName = group.authorName
                                                )
                                            viewModel.startDirectChat(peer, onOpenChat)
                                        },
                                        onToggleMute = { viewModel.toggleMuteStatusAuthor(group.authorUid, true) },
                                        onViewProfile = { onOpenPeerProfile(group.authorUid) }
                                    )
                                }
                            }

                            if (mutedGroups.isNotEmpty()) {
                                item(key = "header_muted") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { mutedExpanded = !mutedExpanded }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Muted Updates (${mutedGroups.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textMuted,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        HorizontalDivider(
                                            modifier = Modifier.weight(1f),
                                            color = colors.divider.copy(alpha = 0.7f),
                                            thickness = 0.8.dp
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = if (mutedExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = "Toggle muted updates",
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (mutedExpanded) {
                                    items(mutedGroups, key = { "muted_${it.authorUid}" }) { group ->
                                        ContactStatusRow(
                                            group = group,
                                            neonEmerald = neonEmerald,
                                            isViewedSection = !group.hasUnseen,
                                            onClick = { onOpenStatusViewer(group.statuses.first().id) },
                                            onMessageAuthor = {
                                                val peer = (usersState as? UiState.Success)?.data
                                                    ?.firstOrNull { it.userId == group.authorUid }
                                                    ?: com.example.data.model.UserProfile(
                                                        userId = group.authorUid,
                                                        displayName = group.authorName
                                                    )
                                                viewModel.startDirectChat(peer, onOpenChat)
                                            },
                                            onToggleMute = { viewModel.toggleMuteStatusAuthor(group.authorUid, false) },
                                            onViewProfile = { onOpenPeerProfile(group.authorUid) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom-right neon emerald Eye FAB matching reference screenshot
        FloatingActionButton(
            onClick = {
                val nextUnseen = recentGroups.firstOrNull()?.statuses?.firstOrNull { !viewModel.isStatusSeen(it) }
                    ?: myStatuses.firstOrNull()
                if (nextUnseen != null) {
                    onOpenStatusViewer(nextUnseen.id)
                } else {
                    onOpenStatusCreator()
                }
            },
            containerColor = neonEmerald,
            contentColor = Color.White,
            shape = CircleShape,
            elevation = FloatingActionButtonDefaults.elevation(8.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 20.dp)
                .size(58.dp)
                .testTag("status_eye_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = "Watch updates",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }

    if (showMyStatusesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMyStatusesSheet = false },
            containerColor = colors.surfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My Status (${myStatuses.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    TextButton(onClick = {
                        showMyStatusesSheet = false
                        onOpenStatusCreator()
                    }) {
                        Icon(Icons.Filled.Add, null, tint = neonEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add New", color = neonEmerald)
                    }
                }

                myStatuses.forEach { st ->
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showMyStatusesSheet = false
                                onOpenStatusViewer(st.id)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatNovaAvatar(
                                name = st.authorName,
                                photoBase64 = if (st.statusType == "IMAGE" || st.statusType == "VIDEO") st.mediaBase64 else null,
                                size = 46.dp,
                                storyRingColor = neonEmerald
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = st.caption.ifBlank { "${st.statusType.lowercase().replaceFirstChar { it.uppercase() }} status" },
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${st.viewerUids.size} views • ${StatusMediaHelper.formatRelativeStatusTime(st.createdAt?.toDate()?.time)}",
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { viewModel.deleteStatus(st) }) {
                                Icon(Icons.Filled.Delete, "Delete status", tint = colors.danger)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MyStatusHeroCard(
    displayName: String,
    photoBase64: String?,
    avatarHue: Long,
    myStatuses: List<StatusUpdate>,
    privacyMode: String,
    cardColor: Color,
    neonEmerald: Color,
    onOpenCreator: () -> Unit,
    onOpenMyViewer: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val latest = myStatuses.firstOrNull()
    val privacyLabel = when (privacyMode) {
        "MY_CONTACTS_EXCEPT" -> "Custom privacy"
        "ONLY_SHARE_WITH" -> "Selected contacts"
        else -> "My contacts"
    }

    Surface(
        color = cardColor,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, neonEmerald.copy(alpha = 0.18f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = if (myStatuses.isNotEmpty()) onOpenMyViewer else onOpenCreator)
            .testTag("updates_my_status_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clickable(onClick = onOpenCreator)
            ) {
                SegmentedStatusRingAvatar(
                    name = displayName,
                    photoBase64 = photoBase64,
                    hue = avatarHue,
                    segmentCount = myStatuses.size.coerceAtLeast(1),
                    unseenColor = neonEmerald,
                    viewedColor = neonEmerald,
                    allSeen = false,
                    size = 62.dp
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(neonEmerald)
                        .border(2.dp, cardColor, CircleShape)
                        .clickable(onClick = onOpenCreator)
                        .testTag("my_status_plus_badge"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add status",
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "My Status",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (latest == null) {
                        "Tap to add status"
                    } else {
                        val rel = StatusMediaHelper.formatRelativeStatusTime(latest.createdAt?.toDate()?.time)
                        val totalViews = myStatuses.sumOf { it.viewerUids.size }
                        "${myStatuses.size} active • $rel • $totalViews views"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = neonEmerald.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenPrivacy)
                    .testTag("my_status_privacy_pill")
            ) {
                Text(
                    text = privacyLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = neonEmerald,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun ContactStatusRow(
    group: AuthorStatusGroup,
    neonEmerald: Color,
    isViewedSection: Boolean,
    onClick: () -> Unit,
    onMessageAuthor: () -> Unit,
    onToggleMute: () -> Unit,
    onViewProfile: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    var showMenu by remember { mutableStateOf(false) }
    val latestStatus = group.statuses.lastOrNull()
    val relativeTime = StatusMediaHelper.formatRelativeStatusTime(group.latestEpochMs)
    val typeTag = when (latestStatus?.statusType) {
        "VIDEO" -> " • Video"
        "VOICE" -> " • Voice"
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("status_row_${group.authorUid}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(60.dp)) {
            SegmentedStatusRingAvatar(
                name = group.authorName,
                photoBase64 = group.authorPhotoBase64,
                hue = group.avatarHue,
                segmentCount = group.statuses.size.coerceAtLeast(1),
                unseenColor = neonEmerald,
                viewedColor = Color(0xFF5A6560),
                allSeen = !group.hasUnseen,
                size = 60.dp
            )
            if (isViewedSection) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(21.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2B3330))
                        .border(1.8.dp, colors.background, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DoneAll,
                        contentDescription = "Viewed",
                        tint = Color(0xFFD5DFDA),
                        modifier = Modifier.size(12.dp)
                    )
                }
            } else if (latestStatus?.statusType == "VIDEO" || latestStatus?.statusType == "VOICE") {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF14241B))
                        .border(1.5.dp, neonEmerald, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (latestStatus.statusType == "VIDEO") Icons.Filled.Videocam else Icons.Filled.Mic,
                        contentDescription = null,
                        tint = neonEmerald,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }

        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.authorName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (group.hasUnseen) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isViewedSection) colors.textSecondary else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$relativeTime$typeTag",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Contact status options",
                    tint = colors.textSecondary
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = colors.surfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("View Status", color = colors.textPrimary) },
                    leadingIcon = { Icon(Icons.Filled.Visibility, null, tint = neonEmerald) },
                    onClick = { showMenu = false; onClick() }
                )
                DropdownMenuItem(
                    text = { Text("Message ${group.authorName}", color = colors.textPrimary) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Chat, null, tint = colors.textPrimary) },
                    onClick = { showMenu = false; onMessageAuthor() }
                )
                DropdownMenuItem(
                    text = { Text(if (group.isMuted) "Unmute Updates" else "Mute Updates", color = colors.textPrimary) },
                    leadingIcon = {
                        Icon(
                            if (group.isMuted) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            null,
                            tint = colors.textSecondary
                        )
                    },
                    onClick = { showMenu = false; onToggleMute() }
                )
                DropdownMenuItem(
                    text = { Text("View Profile", color = colors.textPrimary) },
                    leadingIcon = { Icon(Icons.Filled.Person, null, tint = colors.textSecondary) },
                    onClick = { showMenu = false; onViewProfile() }
                )
            }
        }
    }
}

@Composable
fun SegmentedStatusRingAvatar(
    name: String,
    photoBase64: String?,
    hue: Long,
    segmentCount: Int,
    unseenColor: Color,
    viewedColor: Color,
    allSeen: Boolean,
    size: androidx.compose.ui.unit.Dp
) {
    val ringColor = if (allSeen) viewedColor else unseenColor
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 2.6.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val segments = segmentCount.coerceIn(1, 16)
            if (segments == 1) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            } else {
                val gapDeg = 8f
                val sweep = (360f - gapDeg * segments) / segments
                for (i in 0 until segments) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f + i * (sweep + gapDeg),
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }
        ChatNovaAvatar(
            name = name,
            photoBase64 = photoBase64,
            hue = hue,
            size = size - 8.dp
        )
    }
}

@Composable
private fun StatusSectionDividerHeader(title: String) {
    val colors = LocalChatNovaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textSecondary,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.width(12.dp))
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = colors.divider.copy(alpha = 0.7f),
            thickness = 0.8.dp
        )
    }
}

@Composable
private fun StatusAuroraWaveBackdrop(accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent)
            )
        )
        val wave1 = Path().apply {
            moveTo(0f, h * 0.68f)
            cubicTo(w * 0.28f, h * 0.35f, w * 0.68f, h * 0.92f, w, h * 0.42f)
        }
        drawPath(
            path = wave1,
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, accent.copy(alpha = 0.28f), accent.copy(alpha = 0.12f))
            ),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        val wave2 = Path().apply {
            moveTo(0f, h * 0.82f)
            cubicTo(w * 0.36f, h * 0.96f, w * 0.62f, h * 0.45f, w, h * 0.62f)
        }
        drawPath(
            path = wave2,
            brush = Brush.horizontalGradient(
                listOf(accent.copy(alpha = 0.08f), accent.copy(alpha = 0.22f), Color.Transparent)
            ),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
