package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusPrivacyScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val users = (usersState as? UiState.Success)?.data ?: emptyList()

    var selectedMode by remember(settings.statusPrivacyMode) {
        mutableStateOf(settings.statusPrivacyMode)
    }
    val excludedUids = remember(settings.statusExcludedUids) {
        mutableStateListOf<String>().apply { addAll(settings.statusExcludedUids) }
    }
    val includedUids = remember(settings.statusIncludedUids) {
        mutableStateListOf<String>().apply { addAll(settings.statusIncludedUids) }
    }
    var contactFilter by remember { mutableStateOf("") }

    val eligibleContacts = remember(contacts, contactFilter) {
        contacts.filter { !it.blocked }
            .filter { c ->
                contactFilter.isBlank() ||
                    c.displayName.contains(contactFilter.trim(), ignoreCase = true) ||
                    c.username.contains(contactFilter.trim(), ignoreCase = true)
            }
            .sortedBy { it.displayName }
    }

    val neonEmerald = if (colors.isDark) Color(0xFF00E676) else colors.accent

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Status Privacy", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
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
            Text(
                text = "Who can see my status updates",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Changes update your active 24-hour updates immediately and protect future status shares.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            PrivacyOptionCard(
                title = "My Contacts",
                subtitle = "Share with all your non-blocked ChatNova contacts",
                icon = Icons.Filled.Groups,
                selected = selectedMode == "MY_CONTACTS",
                accent = neonEmerald,
                testTag = "privacy_opt_my_contacts"
            ) {
                selectedMode = "MY_CONTACTS"
            }

            PrivacyOptionCard(
                title = "My Contacts Except...",
                subtitle = if (excludedUids.isEmpty()) "Hide from specific contacts" else "Excluded ${excludedUids.size} contact(s)",
                icon = Icons.Filled.PersonOff,
                selected = selectedMode == "MY_CONTACTS_EXCEPT",
                accent = neonEmerald,
                testTag = "privacy_opt_except"
            ) {
                selectedMode = "MY_CONTACTS_EXCEPT"
            }

            PrivacyOptionCard(
                title = "Only Share With...",
                subtitle = if (includedUids.isEmpty()) "Select specific contacts allowed to view" else "Sharing with ${includedUids.size} contact(s)",
                icon = Icons.Filled.Lock,
                selected = selectedMode == "ONLY_SHARE_WITH",
                accent = neonEmerald,
                testTag = "privacy_opt_only_share"
            ) {
                selectedMode = "ONLY_SHARE_WITH"
            }

            if (selectedMode != "MY_CONTACTS") {
                HorizontalDivider(color = colors.divider)
                OutlinedTextField(
                    value = contactFilter,
                    onValueChange = { contactFilter = it },
                    placeholder = { Text("Search contacts...", color = colors.textMuted) },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = colors.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = neonEmerald,
                        unfocusedBorderColor = colors.divider,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (eligibleContacts.isEmpty()) {
                        item {
                            Text(
                                text = "No contacts found. Add contacts from New Chat or Contact Discovery first.",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        items(eligibleContacts, key = { it.contactUid }) { contact ->
                            val targetList = if (selectedMode == "MY_CONTACTS_EXCEPT") excludedUids else includedUids
                            val checked = contact.contactUid in targetList
                            val userObj = users.firstOrNull { it.userId == contact.contactUid }
                            Surface(
                                color = colors.surface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) targetList.remove(contact.contactUid)
                                        else targetList.add(contact.contactUid)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChatNovaAvatar(
                                        name = contact.displayName,
                                        photoBase64 = userObj?.photoBase64,
                                        size = 42.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(contact.displayName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                        Text("@${contact.username}", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            if (checked) targetList.remove(contact.contactUid)
                                            else targetList.add(contact.contactUid)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = neonEmerald)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            Button(
                onClick = {
                    viewModel.updateStatusPrivacy(
                        mode = selectedMode,
                        excludedUids = excludedUids.toList(),
                        includedUids = includedUids.toList()
                    ) {
                        onBack()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = neonEmerald, contentColor = Color.Black),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_status_privacy_btn")
            ) {
                Icon(Icons.Filled.Check, null)
                Spacer(Modifier.width(8.dp))
                Text("Save Privacy Preferences", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PrivacyOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (selected) accent else colors.divider),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, title, tint = if (selected) accent else colors.textSecondary)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = accent)
            )
        }
    }
}
