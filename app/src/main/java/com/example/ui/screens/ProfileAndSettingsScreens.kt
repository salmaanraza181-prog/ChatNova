package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BiometricHelper
import com.example.core.QrCodeHelper
import com.example.core.signOutUser
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.FilterChipDefaults
import com.example.ui.theme.ChatNovaThemePresets
import com.example.ui.theme.ThemePresetSpec
import com.example.ui.theme.resolveThemePresetSpec

@Composable
fun SettingsHubScreen(
    viewModel: ChatNovaViewModel,
    onOpenProfile: () -> Unit,
    onNavigateSubScreen: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val profile by viewModel.myProfile.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        }
        item {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenProfile).testTag("settings_profile_card")
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChatNovaAvatar(profile?.displayName ?: "Me", profile?.photoBase64, profile?.avatarHue ?: 145L, size = 60.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.displayName ?: "ChatNova User", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Text("@${profile?.username ?: "user"} • ${profile?.chatNovaId ?: "CN-0000"}", color = colors.accent, style = MaterialTheme.typography.bodySmall)
                        Text(profile?.bio.orEmpty().ifBlank { "Connect Beyond Messages" }, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Icon(Icons.Filled.QrCode2, "Profile QR", tint = colors.accent)
                }
            }
        }

        item { SettingsMenuTile(Icons.Filled.Lock, "Private Vault", "Biometric & PIN locked notes & secrets") { onNavigateSubScreen("vault") } }
        item { SettingsMenuTile(Icons.Filled.ScheduleSend, "Scheduled Messages", "Manage queued messages") { onNavigateSubScreen("scheduled") } }
        item { SettingsMenuTile(Icons.Filled.PrivacyTip, "Privacy & Visibility", "Online status, last seen, photo visibility, read receipts") { onNavigateSubScreen("privacy") } }
        item { SettingsMenuTile(Icons.Filled.Security, "Security & App Lock", "App PIN, biometrics, two-step, account deletion") { onNavigateSubScreen("security") } }
        item { SettingsMenuTile(Icons.Filled.Notifications, "Notification Settings", "Message tones, vibration & previews") { onNavigateSubScreen("notification_settings") } }
        item { SettingsMenuTile(Icons.Filled.Storage, "Storage Usage", "Cache footprint, data saver & cleanup") { onNavigateSubScreen("storage_usage") } }
        item { SettingsMenuTile(Icons.Filled.Block, "Blocked Users", "Manage blocked contacts") { onNavigateSubScreen("blocked_users") } }
        item { SettingsMenuTile(Icons.Filled.Palette, "Themes & Appearance", "5 signature themes, Dark/Light mode, font size & AI") { onNavigateSubScreen("appearance") } }
        item { SettingsMenuTile(Icons.Filled.Devices, "Linked Devices & Sessions", "Active Android devices & login history") { onNavigateSubScreen("devices") } }
        item { SettingsMenuTile(Icons.AutoMirrored.Filled.Help, "Help, Policies & Cloud Info", "Encryption, Firebase setup notes, & support") { onNavigateSubScreen("help") } }

        item {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    signOutUser(credentialManager, scope, onSignOut)
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = colors.danger)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", color = colors.danger, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SettingsMenuTile(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = LocalChatNovaColors.current
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(colors.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, title, tint = colors.accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = colors.textMuted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit,
    onOpenBlockedUsers: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val profile by viewModel.myProfile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val blockedCount = contacts.count { it.blocked }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Visibility", color = colors.textPrimary) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val p = profile
            if (p != null) {
                item {
                    VisibilitySelectorCard(
                        title = "Profile Photo Visibility",
                        selected = p.photoVisibility,
                        onSelect = { vis ->
                            viewModel.updateProfile(
                                p.displayName, p.username, p.bio, p.photoBase64,
                                p.discoverable, p.showOnlineStatus, p.showLastSeen,
                                photoVisibility = vis, lastSeenVisibility = p.lastSeenVisibility, aboutVisibility = p.aboutVisibility
                            )
                        }
                    )
                }
                item {
                    VisibilitySelectorCard(
                        title = "Last Seen Visibility",
                        selected = p.lastSeenVisibility,
                        onSelect = { vis ->
                            viewModel.updateProfile(
                                p.displayName, p.username, p.bio, p.photoBase64,
                                p.discoverable, p.showOnlineStatus, vis != "NOBODY",
                                photoVisibility = p.photoVisibility, lastSeenVisibility = vis, aboutVisibility = p.aboutVisibility
                            )
                        }
                    )
                }
                item {
                    VisibilitySelectorCard(
                        title = "About / Bio Visibility",
                        selected = p.aboutVisibility,
                        onSelect = { vis ->
                            viewModel.updateProfile(
                                p.displayName, p.username, p.bio, p.photoBase64,
                                p.discoverable, p.showOnlineStatus, p.showLastSeen,
                                photoVisibility = p.photoVisibility, lastSeenVisibility = p.lastSeenVisibility, aboutVisibility = vis
                            )
                        }
                    )
                }
                item {
                    SettingSwitchRow("Discoverable by @username", "Allow others to find you without sharing a phone number", p.discoverable) {
                        viewModel.updateProfile(
                            p.displayName, p.username, p.bio, p.photoBase64,
                            it, p.showOnlineStatus, p.showLastSeen,
                            p.photoVisibility, p.lastSeenVisibility, p.aboutVisibility
                        )
                    }
                }
                item {
                    SettingSwitchRow("Show Online Status", "Let contacts see when you are active", p.showOnlineStatus) {
                        viewModel.updateProfile(
                            p.displayName, p.username, p.bio, p.photoBase64,
                            p.discoverable, it, p.showLastSeen,
                            p.photoVisibility, p.lastSeenVisibility, p.aboutVisibility
                        )
                    }
                }
            }
            item {
                SettingSwitchRow("Read Receipts", "Show blue double-ticks when messages are read", settings.readReceipts) {
                    viewModel.updateSettings(settings.copy(readReceipts = it))
                }
            }
            item {
                SettingsMenuTile(
                    icon = Icons.Filled.Block,
                    title = "Blocked Users",
                    subtitle = if (blockedCount == 0) "No blocked users" else "$blockedCount blocked contact(s)",
                    onClick = onOpenBlockedUsers
                )
            }
        }
    }
}

@Composable
private fun VisibilitySelectorCard(
    title: String,
    selected: String,
    onSelect: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    Surface(color = colors.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("EVERYONE" to "Everyone", "CONTACTS" to "Contacts", "NOBODY" to "Nobody").forEach { (key, label) ->
                    val active = selected == key
                    FilterChip(
                        selected = active,
                        onClick = { onSelect(key) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.accent.copy(alpha = 0.2f),
                            selectedLabelColor = colors.accent
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecuritySettingsScreen(viewModel: ChatNovaViewModel, onBack: () -> Unit, onAccountDeleted: () -> Unit) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val priv by viewModel.privateAccount.collectAsStateWithLifecycle()
    val hasPin by viewModel.hasPin.collectAsStateWithLifecycle()
    val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()

    var pinInput by remember { mutableStateOf("") }
    var phoneInput by remember(priv?.userId) { mutableStateOf(priv?.phone.orEmpty()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Security & App Lock", color = colors.textPrimary) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingSwitchRow(
                    title = "Biometric / Device Credential Lock",
                    subtitle = if (BiometricHelper.isBiometricAvailable(context)) "Require biometrics on app launch & Vault" else "Device biometrics unavailable",
                    checked = biometricEnabled,
                    onCheckedChange = { viewModel.setBiometricLock(it) }
                )
            }
            item {
                SettingSwitchRow(
                    title = "Two-Step Verification",
                    subtitle = "Require extra verification for sensitive account actions",
                    checked = priv?.twoStepEnabled ?: false,
                    onCheckedChange = { viewModel.updatePrivateAccount(priv?.phone, it, priv?.appLockEnabled ?: false) }
                )
            }
            item {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6) pinInput = it },
                    label = { Text(if (hasPin) "Change Security PIN (4-6 digits)" else "Set Security PIN (4-6 digits)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { if (pinInput.length >= 4) { viewModel.saveAppPin(pinInput); pinInput = "" } },
                    enabled = pinInput.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save App PIN") }
            }
            item {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("Recovery Phone (Private)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = {
                    viewModel.updatePrivateAccount(phoneInput, priv?.twoStepEnabled ?: false, priv?.appLockEnabled ?: false)
                }) { Text("Save Recovery Phone", color = colors.accent) }
            }
            item {
                HorizontalDivider(color = colors.divider)
                Button(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Delete, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete Account Data")
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Delete Account Data?", color = colors.danger) },
            text = { Text("This removes your ChatNova profile, private settings, and linked device records.", color = colors.textPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteMyAccount(onAccountDeleted)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = Color.White)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageAndAppearanceScreen(viewModel: ChatNovaViewModel, onBack: () -> Unit) {
    val colors = LocalChatNovaColors.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var sliderScale by remember(settings.fontScale) { mutableFloatStateOf(settings.fontScale.toFloat()) }
    val activePreset = remember(settings.themePreset, settings.accentPreset) {
        resolveThemePresetSpec(settings.themePreset, settings.accentPreset)
    }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Themes & Appearance", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("5 Signature Themes", style = MaterialTheme.typography.titleSmall, color = colors.accent, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChatNovaThemePresets.forEach { preset ->
                    ThemePresetPreviewCard(
                        preset = preset,
                        selected = activePreset.id == preset.id,
                        onSelect = {
                            val mappedAccent = when (preset.id) {
                                "MIDNIGHT_SAPPHIRE" -> "CYAN"
                                "ROYAL_AMETHYST" -> "VIOLET"
                                "SOLAR_GOLD" -> "GOLD"
                                else -> "EMERALD"
                            }
                            viewModel.updateSettings(
                                settings.copy(
                                    themePreset = preset.id,
                                    accentPreset = mappedAccent
                                )
                            )
                        }
                    )
                }
            }

            HorizontalDivider(color = colors.divider)

            Text("Brightness Mode", style = MaterialTheme.typography.labelLarge, color = colors.accent)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("DARK" to "Dark", "LIGHT" to "Light", "SYSTEM" to "System").forEach { (mode, label) ->
                    val isSelected = settings.themeMode == mode
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.updateSettings(settings.copy(themeMode = mode)) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.accent.copy(alpha = 0.22f),
                            selectedLabelColor = colors.accent
                        ),
                        modifier = Modifier.testTag("theme_mode_$mode")
                    )
                }
            }

            Text("Font Scale (${"%.2f".format(sliderScale)}x)", style = MaterialTheme.typography.labelLarge, color = colors.accent)
            Slider(
                value = sliderScale,
                onValueChange = { sliderScale = it },
                valueRange = 0.85f..1.30f,
                onValueChangeFinished = {
                    viewModel.updateSettings(settings.copy(fontScale = sliderScale.toDouble()))
                }
            )

            SettingSwitchRow("Nova AI Features", "Enable smart replies, translation, and AI stickers", settings.aiEnabled) {
                viewModel.updateSettings(settings.copy(aiEnabled = it))
            }
            SettingSwitchRow("Data Saver Mode", "Reduce media compression size on metered connections", settings.dataSaver) {
                viewModel.updateSettings(settings.copy(dataSaver = it))
            }
        }
    }
}

@Composable
private fun ThemePresetPreviewCard(
    preset: ThemePresetSpec,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 0.8.dp,
            color = if (selected) preset.accentDark else colors.divider
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .testTag("theme_preset_${preset.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mini Chat UI Swatch Preview
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(preset.darkBg)
                    .border(1.dp, preset.darkElevated, RoundedCornerShape(12.dp))
                    .padding(6.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(preset.darkElevated)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(preset.darkOutgoingBubble)
                                .border(0.8.dp, preset.accentDark.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(preset.darkSurface)
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(preset.accentDark)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(preset.accentDark)
                    )
                    Text(
                        text = preset.title,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = preset.subtitle,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (selected) preset.accentDark else colors.surfaceElevated)
                    .border(1.dp, if (selected) preset.accentDark else colors.divider, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = if (preset.id == "CRIMSON_PULSE") Color.White else Color(0xFF06140C),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateVaultScreen(viewModel: ChatNovaViewModel, onBack: () -> Unit) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val items by viewModel.vaultItems.collectAsStateWithLifecycle()
    val hasPin by viewModel.hasPin.collectAsStateWithLifecycle()
    val bioEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()

    var unlocked by remember(hasPin, bioEnabled) { mutableStateOf(!hasPin && !bioEnabled) }
    var showAddDialog by remember { mutableStateOf(false) }

    if (!unlocked) {
        AppLockGateScreen(
            hasPin = hasPin,
            biometricEnabled = bioEnabled,
            onVerifyPin = { pin -> viewModel.prefs.verifyPin(viewModel.currentUserId, pin) },
            onUnlocked = { unlocked = true }
        )
        return
    }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Private Vault", color = colors.textPrimary) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary) } },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) { Icon(Icons.Filled.Add, "Add vault item", tint = colors.accent) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                EmptyStateCard(
                    icon = Icons.Filled.Lock,
                    title = "Private Vault is Empty",
                    subtitle = "Save confidential notes, recovery codes, or personal bookmarks protected by your PIN & biometrics.",
                    actionLabel = "Add Vault Note",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    Surface(color = colors.surfaceElevated, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(item.content, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { viewModel.deleteVaultItem(item.id) }) {
                                Icon(Icons.Filled.Delete, "Delete", tint = colors.danger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("New Vault Item", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Secret Content / Note") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.addVaultItem(title, body, "NOTE")
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledMessagesScreen(viewModel: ChatNovaViewModel, onBack: () -> Unit) {
    val colors = LocalChatNovaColors.current
    val scheduled by viewModel.scheduledMessages.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Scheduled Messages", color = colors.textPrimary) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        if (scheduled.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                EmptyStateCard(
                    icon = Icons.Filled.ScheduleSend,
                    title = "No Scheduled Messages",
                    subtitle = "Schedule messages from inside any chat's attachment menu to send later or dispatch right away."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(scheduled, key = { it.id }) { sched ->
                    val timeStr = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(sched.scheduledAtEpochMs))
                    Surface(color = colors.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sched.chatTitle, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                Text(sched.status, color = colors.accent, style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(sched.text, color = colors.textSecondary)
                            Text("Target: $timeStr", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            if (sched.status == "PENDING") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                    Button(
                                        onClick = { viewModel.sendScheduledNow(sched) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                                    ) { Text("Send Now") }
                                    OutlinedButton(onClick = { viewModel.cancelScheduledMessage(sched.id) }) {
                                        Text("Cancel", color = colors.danger)
                                    }
                                }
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
fun LinkedDevicesScreen(viewModel: ChatNovaViewModel, onBack: () -> Unit) {
    val colors = LocalChatNovaColors.current
    val devices by viewModel.devices.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Linked Devices & Activity", color = colors.textPrimary) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(devices, key = { it.id }) { dev ->
                Surface(color = colors.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Devices, null, tint = colors.accent)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dev.deviceName, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                            Text("${dev.platform} • Last active ${formatTimestampShort(dev.lastActiveAt)}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        TextButton(onClick = { viewModel.revokeDevice(dev.id) }) {
                            Text("Revoke", color = colors.danger)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpAndAboutScreen(onBack: () -> Unit) {
    val colors = LocalChatNovaColors.current
    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Help & Architecture", color = colors.textPrimary) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = colors.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ChatNova — Connect Beyond Messages", style = MaterialTheme.typography.titleMedium, color = colors.accent, fontWeight = FontWeight.Bold)
                    Text("• Real-time Messaging & E2EE: Direct 1:1 chats use AndroidKeyStore EC P-256 + ECDH + AES-256-GCM encryption.", color = colors.textPrimary, style = MaterialTheme.typography.bodySmall)
                    Text("• Nova AI: Powered by Firebase AI Logic (Gemini) and only processes private text when explicitly submitted.", color = colors.textPrimary, style = MaterialTheme.typography.bodySmall)
                    Text("• Real-time Audio/Video Calls: Powered by WebRTC peer-to-peer streams with Firestore signaling.", color = colors.textPrimary, style = MaterialTheme.typography.bodySmall)
                    Text("• Optional Console Setup: Images and voice clips currently compress cleanly into Firestore payloads. Enabling Firebase Cloud Storage and Firebase Cloud Messaging in the Firebase Console enables large file uploads and background push alerts.", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalChatNovaColors.current
    Surface(color = colors.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
