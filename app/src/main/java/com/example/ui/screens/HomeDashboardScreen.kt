package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ChatActivityResolver
import com.example.core.MessageReceiptState
import com.example.data.model.ChatThread
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.ChatNovaBrandHeader
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SkeletonChatRow
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel

@Composable
fun HomeDashboardScreen(
    viewModel: ChatNovaViewModel,
    onOpenChat: (String) -> Unit,
    onOpenNewChat: () -> Unit,
    onOpenNewGroup: () -> Unit,
    onOpenContactDiscovery: () -> Unit,
    onOpenStatusCreator: () -> Unit,
    onOpenTextStatusEditor: () -> Unit,
    onOpenStatusPrivacy: () -> Unit,
    onOpenStatusViewer: (String) -> Unit,
    onOpenCommunityDetail: (String) -> Unit,
    onOpenCallScreen: (String) -> Unit,
    onOpenNovaAi: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPeerProfile: (String) -> Unit,
    onOpenSettingsRoute: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val haptic = LocalHapticFeedback.current

    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val authorStatusGroups by viewModel.statusAuthorGroups.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val participantProfiles by viewModel.participantProfiles.collectAsStateWithLifecycle()
    val keyRingRevision by viewModel.keyRingRevision.collectAsStateWithLifecycle()
    val cachedChatPreviews by viewModel.cachedChatPreviews.collectAsStateWithLifecycle()
    val lockedChatIds by viewModel.lockedChatIds.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()

    // Bottom Navigation: 0 = Chats, 1 = Groups, 2 = Status, 3 = Favorites, 4 = Settings
    var bottomTab by remember { mutableIntStateOf(0) }
    // Top Pills on Home: 0 = Chats, 1 = Updates, 2 = Communities, 3 = Calls
    var topPill by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }

    val unreadNotifs = notifications.count { !it.read }
    val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ChatNovaBottomNavBar(
                selectedIndex = bottomTab,
                onSelect = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    bottomTab = idx
                    if (idx == 0) topPill = 0
                    fabExpanded = false
                }
            )
        },
        floatingActionButton = {
            if (bottomTab != 2 && bottomTab != 4) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedVisibility(
                        visible = fabExpanded,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FabMenuOption(
                                label = "Ask Nova AI",
                                icon = Icons.Filled.AutoAwesome,
                                onClick = {
                                    fabExpanded = false
                                    onOpenNovaAi()
                                }
                            )
                            FabMenuOption(
                                label = "Add Contact",
                                icon = Icons.Filled.PersonAdd,
                                onClick = {
                                    fabExpanded = false
                                    onOpenContactDiscovery()
                                }
                            )
                            FabMenuOption(
                                label = "New Group",
                                icon = Icons.Filled.GroupAdd,
                                onClick = {
                                    fabExpanded = false
                                    onOpenNewGroup()
                                }
                            )
                            FabMenuOption(
                                label = "New Conversation",
                                icon = Icons.AutoMirrored.Filled.Chat,
                                onClick = {
                                    fabExpanded = false
                                    onOpenNewChat()
                                }
                            )
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            fabExpanded = !fabExpanded
                        },
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                        shape = RoundedCornerShape(18.dp),
                        elevation = FloatingActionButtonDefaults.elevation(6.dp),
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("home_fab")
                    ) {
                        Icon(
                            imageVector = if (fabExpanded) Icons.Filled.Close else Icons.Filled.AddComment,
                            contentDescription = "New message or action",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (bottomTab == 2) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                StatusMainTab(
                    viewModel = viewModel,
                    onOpenStatusCreator = onOpenStatusCreator,
                    onOpenTextStatusEditor = onOpenTextStatusEditor,
                    onOpenStatusViewer = onOpenStatusViewer,
                    onOpenStatusPrivacy = onOpenStatusPrivacy,
                    onOpenChat = onOpenChat,
                    onOpenPeerProfile = onOpenPeerProfile,
                    onOpenSettings = { bottomTab = 4 }
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (bottomTab == 4) {
                    SettingsHubScreen(
                        viewModel = viewModel,
                        onOpenProfile = onOpenProfile,
                        onNavigateSubScreen = onOpenSettingsRoute,
                        onSignOut = onSignOut
                    )
                } else {
                // Top Header matching screenshot
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ChatNovaBrandHeader(
                        logoSize = 30.dp,
                        fontSizeSp = 22f,
                        modifier = Modifier.clickable { onOpenProfile() }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenNovaAi,
                            modifier = Modifier.testTag("header_nova_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Nova AI",
                                tint = colors.accent
                            )
                        }
                        IconButton(
                            onClick = onOpenSearch,
                            modifier = Modifier.testTag("header_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = colors.textPrimary
                            )
                        }
                        IconButton(
                            onClick = onOpenStatusCreator,
                            modifier = Modifier.testTag("header_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Camera Status",
                                tint = colors.textPrimary
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("header_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More options",
                                    tint = colors.textPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = colors.surfaceElevated
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Nova AI Assistant", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, tint = colors.accent) },
                                    onClick = { showOverflowMenu = false; onOpenNovaAi() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (unreadNotifs > 0) "Notifications ($unreadNotifs)" else "Notifications",
                                            color = colors.textPrimary
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Notifications, null, tint = colors.textPrimary) },
                                    onClick = { showOverflowMenu = false; onOpenNotifications() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Scheduled Messages", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.ScheduleSend, null, tint = colors.textPrimary) },
                                    onClick = { showOverflowMenu = false; onOpenSettingsRoute("scheduled") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Private Vault", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.Lock, null, tint = colors.accent) },
                                    onClick = { showOverflowMenu = false; onOpenSettingsRoute("vault") }
                                )
                                DropdownMenuItem(
                                    text = { Text("My Profile & QR", color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.PersonAdd, null, tint = colors.textPrimary) },
                                    onClick = { showOverflowMenu = false; onOpenProfile() }
                                )
                            }
                        }
                    }
                }

                // 4 Rounded Pill Navigation Tabs (Chats, Updates, Communities, Calls)
                if (bottomTab == 0) {
                    val pillItems = listOf(
                        Triple(0, "Chats", Icons.AutoMirrored.Filled.Chat),
                        Triple(1, "Updates", Icons.Filled.Update),
                        Triple(2, "Communities", Icons.Filled.Groups),
                        Triple(3, "Calls", Icons.Filled.Call)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pillItems.forEach { (index, label, icon) ->
                            val selected = topPill == index
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(if (selected) colors.accent else colors.surfaceElevated)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (index == 1) {
                                            bottomTab = 2
                                        } else {
                                            topPill = index
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("top_pill_${label.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) colors.onAccent else colors.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = if (bottomTab == 1) "Groups" else "Favorites",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }

                when {
                    bottomTab == 0 && topPill == 2 -> CommunitiesTabContent(
                        viewModel = viewModel,
                        onOpenCommunityDetail = onOpenCommunityDetail
                    )
                    bottomTab == 0 && topPill == 3 -> CallsTabContent(
                        viewModel = viewModel,
                        onOpenCallScreen = onOpenCallScreen
                    )
                    else -> {
                        // Chats / Groups / Favorites list
                        ChatsListContent(
                            uid = viewModel.currentUserId,
                            myProfile = myProfile,
                            allUsers = allUsers,
                            participantProfiles = participantProfiles,
                            chatsState = chatsState,
                            authorStatusGroups = authorStatusGroups,
                            lockedChatIds = lockedChatIds,
                            previewRevision = keyRingRevision + cachedChatPreviews.hashCode(),
                            resolvePreview = { chat -> viewModel.resolveChatPreview(chat) },
                            showStories = (bottomTab == 0 && topPill == 0),
                            groupsOnly = (bottomTab == 1),
                            favoritesOnly = (bottomTab == 3),
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            onOpenChat = onOpenChat,
                            onOpenStatusCreator = onOpenStatusCreator,
                            onOpenStatusViewer = onOpenStatusViewer,
                            onOpenNewChat = onOpenNewChat
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ChatsListContent(
    uid: String,
    myProfile: UserProfile?,
    allUsers: List<UserProfile>,
    participantProfiles: Map<String, UserProfile>,
    chatsState: UiState<List<ChatThread>>,
    authorStatusGroups: List<com.example.ui.viewmodel.AuthorStatusGroup>,
    lockedChatIds: Set<String>,
    previewRevision: Int,
    resolvePreview: (ChatThread) -> String,
    showStories: Boolean,
    groupsOnly: Boolean,
    favoritesOnly: Boolean,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenStatusCreator: () -> Unit,
    onOpenStatusViewer: (String) -> Unit,
    onOpenNewChat: () -> Unit
) {
    val colors = LocalChatNovaColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        if (showStories) {
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { onOpenStatusCreator() }
                                .testTag("my_status_item")
                        ) {
                            Box(modifier = Modifier.size(64.dp)) {
                                ChatNovaAvatar(
                                    name = myProfile?.displayName ?: "Me",
                                    photoBase64 = myProfile?.photoBase64,
                                    hue = myProfile?.avatarHue ?: 145L,
                                    size = 64.dp,
                                    storyRingColor = colors.accent
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 2.dp, y = 2.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                        .border(2.dp, colors.background, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add status",
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = "My Status",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    items(authorStatusGroups.filter { !it.isMuted }, key = { it.authorUid }) { group ->
                        val firstStatus = group.statuses.firstOrNull() ?: return@items
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(68.dp)
                                .clickable { onOpenStatusViewer(firstStatus.id) }
                        ) {
                            ChatNovaAvatar(
                                name = group.authorName,
                                photoBase64 = group.authorPhotoBase64,
                                hue = group.avatarHue,
                                size = 64.dp,
                                storyRingColor = if (!group.hasUnseen) colors.textMuted else colors.accent
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = group.authorName,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Smart Organization Category Chips
        if (!groupsOnly && !favoritesOnly) {
            item {
                val categories = listOf("ALL", "PERSONAL", "FAMILY", "FRIENDS", "WORK", "IMPORTANT", "ARCHIVED")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val active = selectedCategory == cat
                        FilterChip(
                            selected = active,
                            onClick = { onSelectCategory(cat) },
                            label = {
                                Text(
                                    text = cat.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.accent.copy(alpha = 0.18f),
                                selectedLabelColor = colors.accent,
                                containerColor = colors.surface,
                                labelColor = colors.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = colors.divider,
                                selectedBorderColor = colors.accent
                            )
                        )
                    }
                }
            }
        }

        when (chatsState) {
            is UiState.Loading -> {
                items(5) { SkeletonChatRow() }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "Unable to load chats",
                        subtitle = chatsState.message
                    )
                }
            }
            is UiState.Success -> {
                val filtered = chatsState.data.filter { chat ->
                    val archived = uid in chat.archivedByUids
                    when {
                        groupsOnly -> chat.chatType == "GROUP" && !archived
                        favoritesOnly -> (uid in chat.favoriteByUids) && !archived
                        selectedCategory == "ARCHIVED" -> archived
                        selectedCategory == "ALL" -> !archived
                        else -> chat.category == selectedCategory && !archived
                    }
                }.sortedWith(
                    compareByDescending<ChatThread> { uid in it.pinnedByUids }
                        .thenByDescending { it.lastMessageAt?.seconds ?: 0L }
                )

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = if (groupsOnly) Icons.Filled.Groups else if (favoritesOnly) Icons.Filled.Star else Icons.AutoMirrored.Filled.Chat,
                            title = if (groupsOnly) "No group chats yet" else if (favoritesOnly) "No favorite chats yet" else "Start your first conversation",
                            subtitle = "Find friends by @username or ChatNova ID to start messaging with end-to-end encryption and Nova AI.",
                            actionLabel = "New Conversation",
                            onAction = onOpenNewChat
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { chat ->
                        val peerUid = chat.memberUids.firstOrNull { it != uid }
                        val peerUser = peerUid?.let { participantProfiles[it] } ?: allUsers.firstOrNull { it.userId == peerUid }
                        val displayTitle = if (chat.chatType == "DIRECT" && peerUser != null) peerUser.displayName else chat.title
                        val isOnline = chat.chatType == "DIRECT" && peerUser?.online == true && peerUser.showOnlineStatus
                        val isUnread = uid in chat.unreadByUids
                        val isPinned = uid in chat.pinnedByUids
                        val isMuted = uid in chat.mutedByUids
                        val isLocked = chat.id in lockedChatIds
                        val resolvedPreview = remember(
                            chat.id,
                            chat.lastMessageId,
                            chat.lastMessageText,
                            chat.lastMessageCiphertextBase64,
                            chat.lastMessageIvBase64,
                            chat.lastMessageWrappedKeys,
                            chat.lastMessageType,
                            isLocked,
                            previewRevision
                        ) {
                            if (isLocked) "Locked conversation" else resolvePreview(chat)
                        }

                        val lastSenderIsMe = chat.lastMessageSenderId == uid
                        val lastReceiptState = if (lastSenderIsMe) {
                            ChatActivityResolver.resolveReceiptState(
                                memberUids = chat.memberUids,
                                senderId = chat.lastMessageSenderId.orEmpty(),
                                currentUserId = uid,
                                deliveredToUids = chat.lastMessageDeliveredToUids,
                                readByUids = chat.lastMessageReadByUids
                            )
                        } else null

                        ChatRowItem(
                            title = displayTitle,
                            lastMessage = resolvedPreview,
                            lastSenderName = if (chat.chatType == "GROUP") chat.lastMessageSenderName else null,
                            lastSenderIsMe = lastSenderIsMe,
                            lastReceiptState = lastReceiptState,
                            lastMessageType = chat.lastMessageType,
                            timestampText = formatTimestampShort(chat.lastMessageAt ?: chat.createdAt),
                            unread = isUnread,
                            pinned = isPinned,
                            muted = isMuted,
                            online = isOnline,
                            isGroup = chat.chatType == "GROUP",
                            photoBase64 = peerUser?.photoBase64,
                            avatarHue = peerUser?.avatarHue ?: ((chat.title.hashCode().and(0x7fffffff)) % 360).toLong(),
                            onClick = { onOpenChat(chat.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatRowItem(
    title: String,
    lastMessage: String,
    lastSenderName: String?,
    lastSenderIsMe: Boolean,
    lastReceiptState: MessageReceiptState?,
    lastMessageType: String,
    timestampText: String,
    unread: Boolean,
    pinned: Boolean,
    muted: Boolean,
    online: Boolean,
    isGroup: Boolean,
    photoBase64: String?,
    avatarHue: Long,
    onClick: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("chat_row_$title"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatNovaAvatar(
            name = title,
            photoBase64 = photoBase64,
            hue = avatarHue,
            size = 54.dp,
            online = online,
            isGroup = isGroup,
            groupIcon = Icons.Filled.Groups
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (pinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.PushPin, "Pinned", tint = colors.textMuted, modifier = Modifier.size(14.dp))
                    }
                    if (muted) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.VolumeOff, "Muted", tint = colors.textMuted, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = timestampText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unread) colors.accent else colors.textMuted,
                    fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (lastSenderIsMe) {
                        when (lastReceiptState) {
                            MessageReceiptState.READ -> Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = "Seen",
                                tint = colors.readTick,
                                modifier = Modifier.size(16.dp)
                            )
                            MessageReceiptState.DELIVERED -> Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = "Delivered",
                                tint = colors.tickPending,
                                modifier = Modifier.size(16.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Filled.Done,
                                contentDescription = "Sent",
                                tint = colors.tickPending,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                    } else if ((lastMessageType == "IMAGE" || lastMessageType == "AI_STICKER") && !lastMessage.startsWith("📷") && !lastMessage.startsWith("✨")) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = "Photo",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                    } else if (lastMessageType == "VOICE_NOTE" && !lastMessage.startsWith("🎤")) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Voice",
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                    }

                    val previewText = if (!lastSenderName.isNullOrBlank() && !lastSenderIsMe) {
                        "$lastSenderName: $lastMessage"
                    } else {
                        lastMessage
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (unread) colors.textPrimary else colors.textSecondary,
                        fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (unread) {
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(colors.unreadBadgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "1",
                            color = colors.unreadBadgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FabMenuOption(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = colors.surfaceElevated,
            shape = RoundedCornerShape(10.dp),
            shadowElevation = 4.dp
        ) {
            Text(
                text = label,
                color = colors.textPrimary,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = colors.surfaceElevated,
            contentColor = colors.accent,
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    }
}

@Composable
private fun ChatNovaBottomNavBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val items = listOf(
        Triple("Chats", Icons.Filled.Home, Icons.Outlined.Home),
        Triple("Groups", Icons.Filled.Groups, Icons.Outlined.Groups),
        Triple("Status", Icons.Filled.TrackChanges, Icons.Outlined.TrackChanges),
        Triple("Favorites", Icons.Filled.Star, Icons.Outlined.StarBorder),
        Triple("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        HorizontalDivider(color = colors.divider, thickness = 0.8.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, (label, filledIcon, outlinedIcon) ->
                val selected = selectedIndex == idx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(idx) }
                        .padding(vertical = 6.dp)
                        .testTag("bottom_nav_${label.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) filledIcon else outlinedIcon,
                        contentDescription = label,
                        tint = if (selected) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) colors.accent else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
