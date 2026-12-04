package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.QrCodeHelper
import com.example.core.signOutUser
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit,
    onNavigateSubScreen: (String) -> Unit,
    onOpenPhotoViewer: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profile by viewModel.myProfile.collectAsStateWithLifecycle()
    val priv by viewModel.privateAccount.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val authEmail = remember { Firebase.auth.currentUser?.email }

    var showEditDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPhoneDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val b64 = QrCodeHelper.compressUriToBase64(context, uri, maxDim = 420, quality = 72)
            val p = profile
            if (b64 != null && p != null) {
                viewModel.updateProfile(
                    displayName = p.displayName,
                    username = p.username,
                    bio = p.bio,
                    photoBase64 = b64,
                    discoverable = p.discoverable,
                    showOnlineStatus = p.showOnlineStatus,
                    showLastSeen = p.showLastSeen,
                    photoVisibility = p.photoVisibility,
                    lastSeenVisibility = p.lastSeenVisibility,
                    aboutVisibility = p.aboutVisibility
                )
            }
        }
    }

    val qrBmp = remember(profile?.username, profile?.chatNovaId) {
        QrCodeHelper.generateQrBitmap("chatnova://user?username=${profile?.username}&id=${profile?.chatNovaId}", 420)
    }

    val blockedCount = contacts.count { it.blocked }
    val chatCount = (chatsState as? UiState.Success)?.data?.size ?: 0
    val estimatedMb = (chatCount * 4 + (profile?.photoBase64?.length ?: 0) / 1024 + 12)

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                // Hero Banner + Avatar + Identity matching Profile Reference
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.img_profile_cover),
                        contentDescription = "Profile cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Transparent,
                                        colors.background.copy(alpha = 0.92f),
                                        colors.background
                                    )
                                )
                            )
                    )

                    // Top Navigation Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("profile_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                            }
                            Text(
                                text = "Profile",
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showQrDialog = true },
                                modifier = Modifier.testTag("profile_top_qr_button")
                            ) {
                                Icon(Icons.Filled.QrCode2, "QR Code", tint = Color.White)
                            }
                            Box {
                                IconButton(onClick = { showTopMenu = true }) {
                                    Icon(Icons.Filled.MoreVert, "Menu", tint = Color.White)
                                }
                                DropdownMenu(
                                    expanded = showTopMenu,
                                    onDismissRequest = { showTopMenu = false },
                                    containerColor = colors.surfaceElevated
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Change Photo", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Filled.CameraAlt, null, tint = colors.accent) },
                                        onClick = {
                                            showTopMenu = false
                                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Privacy Settings", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Filled.Lock, null, tint = colors.textPrimary) },
                                        onClick = { showTopMenu = false; onNavigateSubScreen("privacy") }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Account Security", color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.Filled.Security, null, tint = colors.textPrimary) },
                                        onClick = { showTopMenu = false; onNavigateSubScreen("security") }
                                    )
                                }
                            }
                        }
                    }

                    // Centered Identity Column overlapping cover bottom
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 86.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clickable { onOpenPhotoViewer(viewModel.currentUserId) }
                                .testTag("profile_avatar_view")
                        ) {
                            ChatNovaAvatar(
                                name = profile?.displayName ?: "Me",
                                photoBase64 = profile?.photoBase64,
                                hue = profile?.avatarHue ?: 145L,
                                size = 112.dp,
                                storyRingColor = colors.accent
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = (-2).dp, y = (-2).dp)
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .border(2.5.dp, colors.background, CircleShape)
                                    .clickable {
                                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    .testTag("profile_change_photo_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Change Profile Photo",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile?.displayName?.ifBlank { "ChatNova User" } ?: "ChatNova User",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified",
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = "@${profile?.username ?: "user"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )

                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = colors.surfaceElevated.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, colors.divider)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = "ChatNova ID",
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "ChatNova ID: ${profile?.chatNovaId ?: "CN-0000"}",
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { showEditDialog = true }
                                .padding(horizontal = 24.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = profile?.bio.orEmpty().ifBlank { "Connect Beyond Messages..." },
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit bio",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            item {
                // 4 Horizontal Action Tiles matching Reference
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileQuickTile(
                        icon = Icons.Filled.Share,
                        label = "Share Profile",
                        modifier = Modifier.weight(1f).testTag("profile_share_button"),
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Connect with me on ChatNova!\nName: ${profile?.displayName}\nUsername: @${profile?.username}\nChatNova ID: ${profile?.chatNovaId}"
                                )
                            }
                            context.startActivity(Intent.createChooser(share, "Share Profile"))
                        }
                    )
                    ProfileQuickTile(
                        icon = Icons.Filled.QrCode2,
                        label = "QR Code",
                        modifier = Modifier.weight(1f).testTag("profile_qr_tile"),
                        onClick = { showQrDialog = true }
                    )
                    ProfileQuickTile(
                        icon = Icons.Filled.Edit,
                        label = "Edit Profile",
                        modifier = Modifier.weight(1f).testTag("profile_edit_tile"),
                        onClick = { showEditDialog = true }
                    )
                    ProfileQuickTile(
                        icon = Icons.Filled.MoreHoriz,
                        label = "More",
                        modifier = Modifier.weight(1f).testTag("profile_more_tile"),
                        onClick = { showMoreSheet = true }
                    )
                }
            }

            item {
                // Contact Info Card (Phone + Email with Copy icons)
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.8.dp, colors.divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column {
                        val phoneText = priv?.phone?.takeIf { it.isNotBlank() } ?: "Not linked (tap to add)"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPhoneDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Phone, "Phone", tint = colors.accent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Phone Number", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                Text(phoneText, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            }
                            if (!priv?.phone.isNullOrBlank()) {
                                IconButton(onClick = {
                                    copyText(context, "Phone Number", priv?.phone.orEmpty())
                                    viewModel.showBanner("Phone number copied")
                                }) {
                                    Icon(Icons.Filled.ContentCopy, "Copy Phone", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            } else {
                                Icon(Icons.Filled.Edit, "Add Phone", tint = colors.accent, modifier = Modifier.size(18.dp))
                            }
                        }

                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))

                        val emailText = authEmail ?: priv?.email ?: "No email linked"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Email, "Email", tint = colors.accent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Email Address", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                Text(emailText, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            }
                            IconButton(onClick = {
                                copyText(context, "Email Address", emailText)
                                viewModel.showBanner("Email copied")
                            }) {
                                Icon(Icons.Filled.ContentCopy, "Copy Email", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            item {
                // Grouped Settings Card matching Reference Order
                val twoStepOn = priv?.twoStepEnabled == true
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.8.dp, colors.divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column {
                        ProfileSettingsRow(
                            icon = Icons.Filled.Security,
                            title = "Account Security",
                            subtitle = if (twoStepOn) "Two-step verification is ON" else "Two-step verification is OFF",
                            subtitleColor = if (twoStepOn) colors.accent else colors.textSecondary,
                            trailingBadge = {
                                if (twoStepOn) {
                                    Surface(
                                        color = colors.accent.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DoneAll,
                                            contentDescription = "Enabled",
                                            tint = colors.accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                }
                            },
                            onClick = { onNavigateSubScreen("security") }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.Filled.Lock,
                            title = "Privacy Settings",
                            subtitle = "Control who can see your info",
                            onClick = { onNavigateSubScreen("privacy") }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.Filled.Devices,
                            title = "Linked Devices",
                            subtitle = "Manage your devices",
                            onClick = { onNavigateSubScreen("devices") }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.Filled.Storage,
                            title = "Storage Usage",
                            subtitle = "$estimatedMb MB cached • Manage cache",
                            onClick = { onNavigateSubScreen("storage_usage") }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.Filled.Block,
                            title = "Blocked Users",
                            subtitle = if (blockedCount == 0) "Manage blocked contacts" else "$blockedCount blocked contact(s)",
                            onClick = { onNavigateSubScreen("blocked_users") }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.Filled.Notifications,
                            title = "Notification Settings",
                            subtitle = "Message tones, vibration & previews",
                            onClick = { onNavigateSubScreen("notification_settings") }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.AutoMirrored.Filled.Help,
                            title = "Help & Support",
                            subtitle = "Get help or contact us",
                            onClick = { onNavigateSubScreen("help") }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.Filled.Info,
                            title = "About ChatNova",
                            subtitle = "Version 1.0.0",
                            onClick = { showAboutDialog = true }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            item {
                // Bottom Side-by-Side Pill Buttons: Logout | Delete Account
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { signOutUser(credentialManager, scope, onSignOut) },
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.surface,
                            contentColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("profile_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Logout", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF281214),
                            contentColor = colors.danger
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("profile_delete_account_button")
                    ) {
                        Icon(Icons.Filled.Delete, null, tint = colors.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete Account", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        val p = profile
        var dName by remember(p) { mutableStateOf(p?.displayName.orEmpty()) }
        var uname by remember(p) { mutableStateOf(p?.username.orEmpty()) }
        var uBio by remember(p) { mutableStateOf(p?.bio.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Edit Profile", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = dName, onValueChange = { dName = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = uname, onValueChange = { uname = it }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(value = uBio, onValueChange = { uBio = it }, label = { Text("Bio / About") }, maxLines = 3)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateProfile(
                            displayName = dName,
                            username = uname,
                            bio = uBio,
                            photoBase64 = p?.photoBase64,
                            discoverable = p?.discoverable ?: true,
                            showOnlineStatus = p?.showOnlineStatus ?: true,
                            showLastSeen = p?.showLastSeen ?: true,
                            photoVisibility = p?.photoVisibility ?: "EVERYONE",
                            lastSeenVisibility = p?.lastSeenVisibility ?: "EVERYONE",
                            aboutVisibility = p?.aboutVisibility ?: "EVERYONE"
                        )
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPhoneDialog) {
        var phoneVal by remember(priv) { mutableStateOf(priv?.phone.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showPhoneDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Update Phone Number", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Saving your phone number also enables privacy-preserving contact matching for friends who already have your number.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = phoneVal,
                        onValueChange = { phoneVal = it },
                        label = { Text("Phone (+92 300 1234567)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updatePrivateAccount(phoneVal, priv?.twoStepEnabled ?: false, priv?.appLockEnabled ?: false)
                        showPhoneDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPhoneDialog = false }) { Text("Cancel") } }
        )
    }

    if (showQrDialog) {
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("My ChatNova QR", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("@${profile?.username ?: "user"} • ${profile?.chatNovaId ?: "CN-0000"}", color = colors.accent, fontWeight = FontWeight.SemiBold)
                    if (qrBmp != null) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White).padding(12.dp)) {
                            Image(bitmap = qrBmp.asImageBitmap(), contentDescription = "QR Code", modifier = Modifier.size(190.dp))
                        }
                    }
                    Text("Friends can scan or search your @username or ChatNova ID.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, textAlign = TextAlign.Center)
                }
            },
            confirmButton = {
                Button(
                    onClick = { showQrDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Done") }
            }
        )
    }

    if (showMoreSheet) {
        ModalBottomSheet(onDismissRequest = { showMoreSheet = false }, containerColor = colors.surfaceElevated) {
            Column(modifier = Modifier.padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("More Options", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                ProfileSettingsRow(Icons.Filled.Lock, "Private Vault", "Biometric & PIN locked notes") {
                    showMoreSheet = false; onNavigateSubScreen("vault")
                }
                ProfileSettingsRow(Icons.Filled.Star, "Themes & Appearance", "5 themes, Dark/Light mode, font size, AI") {
                    showMoreSheet = false; onNavigateSubScreen("appearance")
                }
                ProfileSettingsRow(Icons.Filled.CameraAlt, "Upload Profile Photo", "Pick from gallery") {
                    showMoreSheet = false
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("About ChatNova", color = colors.accent, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "ChatNova v1.0.0 — Connect Beyond Messages.\n\nEnd-to-end encrypted direct messaging, real-time WebRTC voice & video calls, Nova AI assistant, and privacy-first contact matching.",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("OK", color = colors.accent) } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Delete Account Data?", color = colors.danger) },
            text = { Text("This permanently deletes your ChatNova profile, private account settings, and linked devices.", color = colors.textPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteMyAccount { Firebase.auth.signOut() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = Color.White)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun OtherUserProfileScreen(
    peerUid: String,
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenCallScreen: (String) -> Unit,
    onOpenPhotoViewer: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val cachedPeer = (usersState as? UiState.Success)?.data?.firstOrNull { it.userId == peerUid }

    var loadedPeer by remember(peerUid) { mutableStateOf<UserProfile?>(cachedPeer) }
    var showReportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(peerUid) {
        viewModel.fetchUserProfile(peerUid) { fetched ->
            if (fetched != null) loadedPeer = fetched
        }
    }

    val peer = loadedPeer ?: cachedPeer
    val contactRecord = contacts.firstOrNull { it.contactUid == peerUid }
    val isBlocked = contactRecord?.blocked == true
    val isFavorite = contactRecord?.favorite == true
    val displayName = peer?.displayName?.ifBlank { "ChatNova User" } ?: contactRecord?.displayName ?: "ChatNova User"

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.img_profile_cover),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(190.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.45f), colors.background)
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("other_profile_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                        }
                        Text("Contact Info", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 78.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clickable { onOpenPhotoViewer(peerUid) }
                        ) {
                            ChatNovaAvatar(
                                name = displayName,
                                photoBase64 = if (peer?.photoVisibility == "NOBODY") null else peer?.photoBase64,
                                hue = peer?.avatarHue ?: 145L,
                                size = 104.dp,
                                online = peer?.online == true && peer.showOnlineStatus,
                                storyRingColor = colors.accent
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(displayName, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Filled.Verified, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        }
                        if (!peer?.username.isNullOrBlank()) {
                            Text("@${peer?.username}", color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!peer?.chatNovaId.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(color = colors.surfaceElevated, shape = RoundedCornerShape(20.dp)) {
                                Text(
                                    "ChatNova ID: ${peer?.chatNovaId}",
                                    color = colors.accent,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (peer?.aboutVisibility != "NOBODY" && !peer?.bio.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = peer?.bio.orEmpty(),
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileQuickTile(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        label = "Message",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val target = peer ?: UserProfile(userId = peerUid, displayName = displayName)
                            viewModel.startDirectChat(target, onOpenChat)
                        }
                    )
                    ProfileQuickTile(
                        icon = Icons.Filled.Call,
                        label = "Audio Call",
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.startCall(peerUid, displayName, false, onOpenCallScreen) }
                    )
                    ProfileQuickTile(
                        icon = Icons.Filled.Videocam,
                        label = "Video Call",
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.startCall(peerUid, displayName, true, onOpenCallScreen) }
                    )
                }
            }

            item {
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.8.dp, colors.divider),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column {
                        ProfileSettingsRow(
                            icon = Icons.Filled.Star,
                            title = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                            subtitle = "Quickly find this contact in Favorites tab",
                            onClick = { viewModel.toggleFavoriteContact(peerUid, !isFavorite) }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.Filled.Block,
                            title = if (isBlocked) "Unblock User" else "Block User",
                            subtitle = if (isBlocked) "Allow messages and calls again" else "Stop receiving messages from $displayName",
                            onClick = { viewModel.toggleBlockUser(peerUid, !isBlocked) }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
                        ProfileSettingsRow(
                            icon = Icons.Filled.Report,
                            title = "Report User",
                            subtitle = "Flag spam or abusive behavior",
                            onClick = { showReportDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Report $displayName", color = colors.textPrimary) },
            text = { OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReport(peerUid, "USER", reason.ifBlank { "Abuse / Spam" })
                        showReportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = Color.White)
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ProfilePictureViewerScreen(
    uid: String,
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit
) {
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()
    var fetchedPeer by remember(uid) { mutableStateOf<UserProfile?>(null) }

    LaunchedEffect(uid) {
        if (uid != viewModel.currentUserId) {
            viewModel.fetchUserProfile(uid) { fetchedPeer = it }
        }
    }

    val target = if (uid == viewModel.currentUserId) myProfile else (fetchedPeer ?: allUsers.firstOrNull { it.userId == uid })
    val bitmap = remember(target?.photoBase64) { QrCodeHelper.decodeBase64ToBitmap(target?.photoBase64) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = newScale
                    offset = if (newScale > 1f) offset + pan else Offset.Zero
                }
            }
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "${target?.displayName ?: "Profile"} photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
        } else {
            Box(modifier = Modifier.align(Alignment.Center)) {
                ChatNovaAvatar(
                    name = target?.displayName ?: "User",
                    photoBase64 = null,
                    hue = target?.avatarHue ?: 145L,
                    size = 200.dp
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("photo_viewer_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Text(
                text = target?.displayName ?: "Profile Photo",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ProfileQuickTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.8.dp, colors.divider),
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, label, tint = colors.accent, modifier = Modifier.size(21.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    subtitleColor: Color? = null,
    trailingBadge: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, title, tint = colors.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = subtitleColor ?: colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        trailingBadge?.invoke()
        Icon(Icons.Filled.ChevronRight, null, tint = colors.textMuted)
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
