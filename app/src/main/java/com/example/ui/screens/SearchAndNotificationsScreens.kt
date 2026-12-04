package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import com.example.ui.viewmodel.NovaAiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    viewModel: ChatNovaViewModel,
    novaAiViewModel: NovaAiViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenCommunity: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val commState by viewModel.communitiesState.collectAsStateWithLifecycle()
    val aiToolState by novaAiViewModel.toolState.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }

    val chats = (chatsState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty().filter { it.userId != viewModel.currentUserId }
    val comms = (commState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Global Search", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("search_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search chats, @usernames, groups, communities...") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = colors.accent) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("global_search_input")
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL", "CHATS", "CONTACTS", "GROUPS", "COMMUNITIES").forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            if (query.isNotBlank()) {
                Button(
                    onClick = {
                        val corpus = chats.map { "${it.title}: ${viewModel.resolveChatPreview(it)}" }
                        novaAiViewModel.naturalLanguageSearch(query, corpus)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceElevated, contentColor = colors.accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AutoAwesome, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Ask Nova AI to search \"$query\"")
                }
            }

            when (val st = aiToolState) {
                is UiState.Loading -> CircularProgressIndicator(color = colors.accent)
                is UiState.Success -> Surface(
                    color = colors.surfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(st.data, color = colors.textPrimary, modifier = Modifier.padding(12.dp))
                }
                is UiState.Error -> Text(st.message, color = colors.danger)
                null -> {}
            }

            val matchedChats = chats.filter {
                val preview = viewModel.resolveChatPreview(it)
                (filter == "ALL" || filter == "CHATS" || (filter == "GROUPS" && it.chatType == "GROUP")) &&
                    (query.isBlank() || it.title.contains(query, true) || preview.contains(query, true))
            }
            val matchedUsers = users.filter {
                (filter == "ALL" || filter == "CONTACTS") &&
                    (query.isBlank() || it.displayName.contains(query, true) || it.username.contains(query, true))
            }
            val matchedComms = comms.filter {
                (filter == "ALL" || filter == "COMMUNITIES") &&
                    (query.isBlank() || it.name.contains(query, true) || it.description.contains(query, true))
            }

            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (matchedChats.isNotEmpty()) {
                    item { Text("Conversations", style = MaterialTheme.typography.labelLarge, color = colors.accent) }
                    items(matchedChats, key = { "sc_${it.id}" }) { chat ->
                        val preview = viewModel.resolveChatPreview(chat)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenChat(chat.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, null, tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(chat.title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text(preview, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        }
                    }
                }
                if (matchedUsers.isNotEmpty()) {
                    item { Text("People", style = MaterialTheme.typography.labelLarge, color = colors.accent) }
                    items(matchedUsers, key = { "su_${it.userId}" }) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.startDirectChat(user, onOpenChat) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatNovaAvatar(user.displayName, user.photoBase64, user.avatarHue, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(user.displayName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("@${user.username}", color = colors.accent, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (matchedComms.isNotEmpty()) {
                    item { Text("Communities", style = MaterialTheme.typography.labelLarge, color = colors.accent) }
                    items(matchedComms, key = { "sk_${it.id}" }) { comm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenCommunity(comm.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Groups, null, tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Text(comm.name, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Notifications & Reminders", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        if (notifications.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                EmptyStateCard(
                    icon = Icons.Filled.Notifications,
                    title = "No notifications yet",
                    subtitle = "Message reminders, scheduled message alerts, and security notifications appear here."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { notif ->
                    Surface(
                        color = if (notif.read) colors.surface else colors.surfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.markNotificationRead(notif.id)
                                val rel = notif.relatedId
                                if (!rel.isNullOrBlank()) onOpenChat(rel)
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(notif.title, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                Text(formatTimestampShort(notif.createdAt), style = MaterialTheme.typography.labelSmall, color = colors.accent)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(notif.body, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
