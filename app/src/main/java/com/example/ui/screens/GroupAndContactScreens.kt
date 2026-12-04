package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.PhoneContactsHelper
import com.example.core.QrCodeHelper
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit,
    onChatOpened: (String) -> Unit,
    onOpenContactDiscovery: () -> Unit,
    onOpenNewGroup: () -> Unit = {}
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val syncResult by viewModel.contactSyncResult.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingContacts.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var showContactsExplain by remember { mutableStateOf(false) }

    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.syncDeviceContacts(context)
        } else {
            viewModel.showBanner("Contacts permission denied. You can still add friends by @username or ChatNova ID.")
        }
    }

    fun triggerContactSync() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.syncDeviceContacts(context)
        } else {
            showContactsExplain = true
        }
    }

    val allUsers = (usersState as? UiState.Success)?.data.orEmpty()
    val savedNonBlocked = contacts.filter { !it.blocked && it.contactUid != viewModel.currentUserId }
    val matchedFromSync = syncResult?.matched.orEmpty()

    // Merge saved contacts and matched phone contacts without dumping strangers
    val myChatNovaContacts = remember(savedNonBlocked, matchedFromSync, allUsers, query) {
        val map = linkedMapOf<String, UserProfile>()
        savedNonBlocked.forEach { rec ->
            val cached = allUsers.firstOrNull { it.userId == rec.contactUid }
            map[rec.contactUid] = cached ?: UserProfile(
                userId = rec.contactUid,
                displayName = rec.displayName,
                username = rec.username,
                chatNovaId = rec.chatNovaId
            )
        }
        matchedFromSync.forEach { m ->
            if (m.profile.userId != viewModel.currentUserId && !map.containsKey(m.profile.userId)) {
                map[m.profile.userId] = m.profile
            }
        }
        map.values.filter {
            query.isBlank() ||
                it.displayName.contains(query, true) ||
                it.username.contains(query, true) ||
                it.chatNovaId.contains(query, true)
        }
    }

    val unmatchedToInvite = remember(syncResult, query) {
        syncResult?.unmatchedToInvite.orEmpty().filter {
            query.isBlank() ||
                it.deviceName.contains(query, true) ||
                it.phoneDisplay.contains(query, true)
        }
    }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("New Conversation", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("new_chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = onOpenContactDiscovery, modifier = Modifier.testTag("new_chat_search_global_btn")) {
                        Icon(Icons.Filled.PersonAdd, "Find by @username or Phone", tint = colors.accent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter my contacts by name, @username, or phone") },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = colors.textSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.divider,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
            }

            item {
                // Quick Action Cards
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.8.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenNewGroup() }.testTag("new_chat_new_group_tile")
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.GroupAdd, null, tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("New Group", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("Start a group conversation with your contacts", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.8.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth().clickable { triggerContactSync() }.testTag("sync_contacts_button")
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Contacts, null, tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sync Phone Contacts", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("Find friends on ChatNova using private hashed matching", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            if (isSyncing) {
                                CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Sync, "Sync", tint = colors.accent)
                            }
                        }
                    }

                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.8.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenContactDiscovery() }.testTag("search_by_id_tile")
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PersonAdd, null, tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Search by @username, Phone, or ChatNova ID", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("Look up anyone on ChatNova securely", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            item {
                Text(
                    text = "My ChatNova Contacts (${myChatNovaContacts.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (myChatNovaContacts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.PersonAdd,
                        title = "No ChatNova Contacts Yet",
                        subtitle = "Sync your phone contacts or search globally by exact @username, phone number, or ChatNova ID.",
                        actionLabel = "Find Contacts",
                        onAction = onOpenContactDiscovery
                    )
                }
            } else {
                items(myChatNovaContacts, key = { it.userId }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.startDirectChat(user, onChatOpened) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChatNovaAvatar(
                            name = user.displayName,
                            photoBase64 = user.photoBase64,
                            hue = user.avatarHue,
                            size = 50.dp,
                            online = user.online && user.showOnlineStatus
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text("@${user.username} • ${user.chatNovaId}", style = MaterialTheme.typography.bodySmall, color = colors.accent)
                        }
                        Text("Message", color = colors.accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (unmatchedToInvite.isNotEmpty()) {
                item {
                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        text = "Invite to ChatNova (${unmatchedToInvite.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                items(unmatchedToInvite, key = { "${it.deviceName}_${it.phoneDisplay}" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChatNovaAvatar(name = item.deviceName, size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.deviceName, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            Text(item.phoneDisplay, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(
                            onClick = {
                                val inviteIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Hey ${item.deviceName}! Join me on ChatNova — secure messaging, voice & video calls, and Nova AI."
                                    )
                                }
                                context.startActivity(Intent.createChooser(inviteIntent, "Invite to ChatNova"))
                            },
                            border = BorderStroke(1.dp, colors.accent)
                        ) {
                            Text("Invite", color = colors.accent)
                        }
                    }
                }
            }
        }
    }

    if (showContactsExplain) {
        AlertDialog(
            onDismissRequest = { showContactsExplain = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Privacy-Preserving Contact Sync", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "ChatNova converts phone numbers on your device using cryptographic HmacSHA256 hashes before checking who is already on ChatNova. Your contacts list is never uploaded or shared publicly.",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showContactsExplain = false
                        contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Allow & Sync") }
            },
            dismissButton = { TextButton(onClick = { showContactsExplain = false }) { Text("Not Now") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit,
    onGroupCreated: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val syncResult by viewModel.contactSyncResult.collectAsStateWithLifecycle()
    val allUsers = (usersState as? UiState.Success)?.data.orEmpty()

    val candidateMembers = remember(contacts, syncResult, allUsers) {
        val map = linkedMapOf<String, UserProfile>()
        contacts.filter { !it.blocked && it.contactUid != viewModel.currentUserId }.forEach { rec ->
            val cached = allUsers.firstOrNull { it.userId == rec.contactUid }
            map[rec.contactUid] = cached ?: UserProfile(
                userId = rec.contactUid,
                displayName = rec.displayName,
                username = rec.username,
                chatNovaId = rec.chatNovaId
            )
        }
        syncResult?.matched.orEmpty().forEach { m ->
            if (m.profile.userId != viewModel.currentUserId) map.putIfAbsent(m.profile.userId, m.profile)
        }
        map.values.toList()
    }

    var groupTitle by remember { mutableStateOf("") }
    var groupDesc by remember { mutableStateOf("") }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Create Group", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            OutlinedTextField(
                value = groupTitle,
                onValueChange = { groupTitle = it },
                label = { Text("Group Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("new_group_title_input")
            )
            OutlinedTextField(
                value = groupDesc,
                onValueChange = { groupDesc = it },
                label = { Text("Description (optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Select Contacts (${selectedUids.size} selected)",
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent
            )
            if (candidateMembers.isEmpty()) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        "Add contacts by @username or sync your address book first to invite them into groups.",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(candidateMembers, key = { it.userId }) { user ->
                        val checked = user.userId in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedUids = if (checked) selectedUids - user.userId else selectedUids + user.userId
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatNovaAvatar(user.displayName, user.photoBase64, user.avatarHue, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                                Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedUids = if (it) selectedUids + user.userId else selectedUids - user.userId
                                },
                                colors = CheckboxDefaults.colors(checkedColor = colors.accent)
                            )
                        }
                    }
                }
            }
            Button(
                onClick = {
                    viewModel.createGroup(groupTitle, groupDesc, selectedUids.toList(), onGroupCreated)
                },
                enabled = groupTitle.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_group_submit_button"),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.GroupAdd, null)
                Spacer(Modifier.width(8.dp))
                Text("Create Group", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    chatId: String,
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val chat = (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == chatId }
    val allUsers = (usersState as? UiState.Success)?.data.orEmpty()

    var title by remember(chat?.id) { mutableStateOf(chat?.title.orEmpty()) }
    var description by remember(chat?.id) { mutableStateOf(chat?.description.orEmpty()) }
    var disappearingSec by remember(chat?.id) { mutableLongStateOf(chat?.disappearingSeconds ?: 0L) }
    var onlyAdminsSend by remember(chat?.id) { mutableStateOf(chat?.onlyAdminsCanSend ?: false) }

    val isAdmin = chat != null && viewModel.currentUserId in chat.adminUids

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Group Info & Settings", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        if (chat == null) return@Scaffold
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    ChatNovaAvatar(chat.title, size = 76.dp, isGroup = true, groupIcon = Icons.Filled.Groups)
                    Spacer(Modifier.height(10.dp))
                    Text(chat.title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Text("${chat.memberUids.size} members", style = MaterialTheme.typography.bodySmall, color = colors.accent)
                }
            }

            if (isAdmin) {
                item {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Group Name") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Group Description") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Only Admins Can Send", color = colors.textPrimary)
                        Switch(checked = onlyAdminsSend, onCheckedChange = { onlyAdminsSend = it })
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Disappearing Messages Timer", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        listOf(0L to "Off", 300L to "5m", 3600L to "1h", 86400L to "24h").forEach { (sec, label) ->
                            OutlinedButton(
                                onClick = { disappearingSec = sec },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (disappearingSec == sec) colors.accent.copy(alpha = 0.2f) else Color.Transparent
                                )
                            ) { Text(label, color = colors.accent) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.updateGroupSettings(chat.id, title, description, disappearingSec, onlyAdminsSend) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                    ) {
                        Icon(Icons.Filled.Check, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Group Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                HorizontalDivider(color = colors.divider)
                Text("Members", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            }

            items(chat.memberUids) { mUid ->
                val member = allUsers.firstOrNull { it.userId == mUid }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChatNovaAvatar(member?.displayName ?: "Member", member?.photoBase64, member?.avatarHue ?: 145L, size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(member?.displayName ?: mUid.take(10), color = colors.textPrimary)
                        if (member != null) Text("@${member.username}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                    if (mUid in chat.adminUids) {
                        Surface(color = colors.accent.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                            Text("Admin", color = colors.accent, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                }
            }

            if (isAdmin) {
                val addable = allUsers.filter { it.userId !in chat.memberUids }
                if (addable.isNotEmpty()) {
                    item {
                        HorizontalDivider(color = colors.divider)
                        Text("Add Contacts to Group", style = MaterialTheme.typography.titleSmall, color = colors.accent)
                    }
                    items(addable, key = { it.userId }) { candidate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.addGroupMember(chat, candidate.userId) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatNovaAvatar(candidate.displayName, candidate.photoBase64, candidate.avatarHue, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(candidate.displayName, modifier = Modifier.weight(1f), color = colors.textPrimary)
                            Text("Add", color = colors.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDiscoveryScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit,
    onChatOpened: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val syncResult by viewModel.contactSyncResult.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingContacts.collectAsStateWithLifecycle()

    var queryInput by remember { mutableStateOf("") }
    var lookupResult by remember { mutableStateOf<UserProfile?>(null) }
    var searched by remember { mutableStateOf(false) }

    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.syncDeviceContacts(context)
        } else {
            viewModel.showBanner("Contacts permission denied.")
        }
    }

    val qrPayload = remember(myProfile) {
        val u = myProfile?.username?.ifBlank { "chatnova" } ?: "chatnova"
        val id = myProfile?.chatNovaId?.ifBlank { "CN-0000" } ?: "CN-0000"
        "chatnova://user?username=$u&id=$id"
    }
    val qrBitmap = remember(qrPayload) { QrCodeHelper.generateQrBitmap(qrPayload, 420) }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Find & Sync Contacts", color = colors.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = { queryInput = it },
                        label = { Text("Enter @username, phone, or ChatNova ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("contact_username_input")
                    )
                    Button(
                        onClick = {
                            searched = true
                            val dial = PhoneContactsHelper.defaultDialCode(context)
                            viewModel.lookupAndAddContact(queryInput, dial) { lookupResult = it }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.height(54.dp).testTag("lookup_username_button")
                    ) {
                        Text("Find", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (searched) {
                item {
                    val found = lookupResult
                    if (found != null) {
                        val isMe = found.userId == viewModel.currentUserId
                        Surface(
                            color = colors.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatNovaAvatar(found.displayName, found.photoBase64, found.avatarHue, size = 50.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(found.displayName, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                    Text("@${found.username} • ${found.chatNovaId}", color = colors.accent, style = MaterialTheme.typography.bodySmall)
                                }
                                if (isMe) {
                                    Text("You", color = colors.textMuted, fontWeight = FontWeight.SemiBold)
                                } else {
                                    Button(
                                        onClick = { viewModel.startDirectChat(found, onChatOpened) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                        modifier = Modifier.testTag("discovery_message_button")
                                    ) { Text("Message") }
                                }
                            }
                        }
                    } else {
                        Text("No discoverable user found for \"$queryInput\".", color = colors.textSecondary)
                    }
                }
            }

            item {
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.8.dp, colors.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Contacts, null, tint = colors.accent)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sync Phone Address Book", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("Privacy-preserving HmacSHA256 phone number matching", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
                                if (granted) viewModel.syncDeviceContacts(context)
                                else contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
                            },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                            modifier = Modifier.fillMaxWidth().testTag("discovery_sync_contacts_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(color = colors.onAccent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Sync, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Sync Contacts Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (syncResult != null && syncResult!!.matched.isNotEmpty()) {
                item {
                    Text("Matched Phone Contacts", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                }
                items(syncResult!!.matched, key = { it.profile.userId }) { m ->
                    Surface(color = colors.surfaceElevated, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            ChatNovaAvatar(m.profile.displayName, m.profile.photoBase64, m.profile.avatarHue, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.profile.displayName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text("${m.deviceName} • @${m.profile.username}", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            Button(
                                onClick = { viewModel.startDirectChat(m.profile, onChatOpened) },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                            ) { Text("Message") }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = colors.divider)
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.QrCode2, null, tint = colors.accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Your ChatNova Identity", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        }
                        Text("@${myProfile?.username ?: "user"} • ${myProfile?.chatNovaId ?: "CN-0000"}", color = colors.accent, fontWeight = FontWeight.SemiBold)
                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(12.dp)
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "My ChatNova QR Code",
                                    modifier = Modifier.size(180.dp)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Connect with me on ChatNova! Username: @${myProfile?.username ?: ""} (${myProfile?.chatNovaId ?: ""})"
                                    )
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share ChatNova ID"))
                            }
                        ) {
                            Icon(Icons.Filled.Share, null, tint = colors.accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Share My @username", color = colors.accent)
                        }
                    }
                }
            }
        }
    }
}
