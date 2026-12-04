package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedUsersScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()
    val blockedContacts = contacts.filter { it.blocked }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Blocked Users", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("blocked_users_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        if (blockedContacts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                EmptyStateCard(
                    icon = Icons.Filled.Block,
                    title = "No Blocked Users",
                    subtitle = "Blocked contacts cannot call you or message you. You can unblock any user from here."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(blockedContacts, key = { it.contactUid }) { contact ->
                    val peer = allUsers.firstOrNull { it.userId == contact.contactUid }
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.8.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatNovaAvatar(
                                name = contact.displayName,
                                photoBase64 = peer?.photoBase64,
                                hue = peer?.avatarHue ?: 145L,
                                size = 46.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.displayName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("@${contact.username}", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(
                                onClick = { viewModel.toggleBlockUser(contact.contactUid, false) },
                                border = BorderStroke(1.dp, colors.accent)
                            ) {
                                Text("Unblock", color = colors.accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageUsageScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessages.collectAsStateWithLifecycle()

    var cacheBytes by remember { mutableLongStateOf(directorySizeBytes(context.cacheDir)) }
    val chatsCount = (chatsState as? UiState.Success)?.data?.size ?: 0
    val mediaBytesEstimate = ((messagesState as? UiState.Success)?.data?.sumOf {
        (it.mediaBase64?.length ?: 0) + it.text.length
    } ?: 0).toLong() + (chatsCount * 18_500L)
    val totalMb = ((cacheBytes + mediaBytesEstimate) / (1024f * 1024f)).coerceAtLeast(0.1f)
    val quotaRatio = (totalMb / 1024f).coerceIn(0.02f, 1f)

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Storage & Network Usage", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("storage_usage_back")) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.8.dp, colors.divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Storage, null, tint = colors.accent)
                        Spacer(Modifier.width(10.dp))
                        Text("Local Cache & Chat Footprint", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                    }
                    Text("${"%.2f".format(totalMb)} MB used locally", color = colors.accent, fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(
                        progress = { quotaRatio },
                        color = colors.accent,
                        trackColor = colors.surfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    HorizontalDivider(color = colors.divider)
                    Text("• Active Threads: $chatsCount", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                    Text("• Temporary Cache Files: ${cacheBytes / 1024} KB", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }

            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Data Saver Mode", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Compress images aggressively on cellular data", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = settings.dataSaver,
                        onCheckedChange = { viewModel.updateSettings(settings.copy(dataSaver = it)) }
                    )
                }
            }

            Button(
                onClick = {
                    scope.launch {
                        val cleared = viewModel.prefs.clearDraftsAndCache(viewModel.currentUserId)
                        cacheBytes = directorySizeBytes(context.cacheDir)
                        viewModel.showBanner("Cleared cache & $cleared saved draft(s)")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("clear_cache_button")
            ) {
                Icon(Icons.Filled.CleaningServices, null)
                Spacer(Modifier.width(8.dp))
                Text("Clear Drafts & Temp Cache", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val notifPrefs by viewModel.prefs.observeNotificationPrefs(viewModel.currentUserId)
        .collectAsStateWithLifecycle(initialValue = emptyMap())

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Notification Settings", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notif_settings_back")) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NotifToggleCard(
                title = "All Notifications",
                subtitle = "Master switch for messages, calls & reminders",
                checked = settings.notificationsEnabled,
                onCheckedChange = { viewModel.updateSettings(settings.copy(notificationsEnabled = it)) }
            )
            NotifToggleCard(
                title = "Message Tones",
                subtitle = "Play sound when receiving new messages",
                checked = notifPrefs["sound"] ?: true,
                onCheckedChange = {
                    scope.launch { viewModel.prefs.setNotificationPref(viewModel.currentUserId, "sound", it) }
                }
            )
            NotifToggleCard(
                title = "Vibrate on Message & Call",
                subtitle = "Tactile alert for incoming activity",
                checked = notifPrefs["vibrate"] ?: true,
                onCheckedChange = {
                    scope.launch { viewModel.prefs.setNotificationPref(viewModel.currentUserId, "vibrate", it) }
                }
            )
            NotifToggleCard(
                title = "Reaction Alerts",
                subtitle = "Notify when contacts react to your messages",
                checked = notifPrefs["reactions"] ?: true,
                onCheckedChange = {
                    scope.launch { viewModel.prefs.setNotificationPref(viewModel.currentUserId, "reactions", it) }
                }
            )
            NotifToggleCard(
                title = "High-Priority Previews",
                subtitle = "Show sender name and message snippet in alerts",
                checked = notifPrefs["preview"] ?: true,
                onCheckedChange = {
                    scope.launch { viewModel.prefs.setNotificationPref(viewModel.currentUserId, "preview", it) }
                }
            )
        }
    }
}

@Composable
private fun NotifToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalChatNovaColors.current
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.8.dp, colors.divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Notifications, null, tint = colors.accent)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

private fun directorySizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
