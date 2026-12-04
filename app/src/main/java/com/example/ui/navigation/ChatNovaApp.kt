package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.authStateFlow
import com.example.data.model.UiState
import com.example.ui.screens.AppLockGateScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlockedUsersScreen
import com.example.ui.screens.CallScreen
import com.example.ui.screens.CommunityDetailScreen
import com.example.ui.screens.ContactDiscoveryScreen
import com.example.ui.screens.ConversationScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.GroupInfoScreen
import com.example.ui.screens.HelpAndAboutScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LinkedDevicesScreen
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.NewGroupScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.NovaAiScreen
import com.example.ui.screens.OtherUserProfileScreen
import com.example.ui.screens.PrivacySettingsScreen
import com.example.ui.screens.PrivateVaultScreen
import com.example.ui.screens.ProfilePictureViewerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ScheduledMessagesScreen
import com.example.ui.screens.SecuritySettingsScreen
import com.example.ui.screens.StatusCreatorScreen
import com.example.ui.screens.StatusPrivacyScreen
import com.example.ui.screens.StatusViewerScreen
import com.example.ui.screens.StorageAndAppearanceScreen
import com.example.ui.screens.StorageUsageScreen
import com.example.ui.screens.TextStatusEditorScreen
import com.example.ui.theme.ChatNovaTheme
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import com.example.ui.viewmodel.NovaAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private object Routes {
    const val HOME = "home"
    const val CHAT = "chat/{chatId}"
    const val NEW_CHAT = "new_chat"
    const val NEW_GROUP = "new_group"
    const val GROUP_INFO = "group_info/{chatId}"
    const val CONTACT_DISCOVERY = "contact_discovery"
    const val STATUS_CREATOR = "status_creator"
    const val TEXT_STATUS_EDITOR = "text_status_editor"
    const val STATUS_PRIVACY = "status_privacy"
    const val STATUS_VIEWER = "status_viewer/{statusId}"
    const val COMMUNITY_DETAIL = "community_detail/{communityId}"
    const val CALL = "call/{callId}"
    const val NOVA_AI = "nova_ai"
    const val SEARCH = "search"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"
    const val OTHER_PROFILE = "other_profile/{uid}"
    const val PHOTO_VIEWER = "photo_viewer/{uid}"
    const val PRIVACY = "privacy"
    const val SECURITY = "security"
    const val APPEARANCE = "appearance"
    const val VAULT = "vault"
    const val SCHEDULED = "scheduled"
    const val DEVICES = "devices"
    const val BLOCKED_USERS = "blocked_users"
    const val STORAGE_USAGE = "storage_usage"
    const val NOTIFICATION_SETTINGS = "notification_settings"
    const val HELP = "help"

    fun chat(id: String) = "chat/${Uri.encode(id)}"
    fun groupInfo(id: String) = "group_info/${Uri.encode(id)}"
    fun statusViewer(id: String) = "status_viewer/${Uri.encode(id)}"
    fun communityDetail(id: String) = "community_detail/${Uri.encode(id)}"
    fun call(id: String) = "call/${Uri.encode(id)}"
    fun otherProfile(uid: String) = "other_profile/${Uri.encode(uid)}"
    fun photoViewer(uid: String) = "photo_viewer/${Uri.encode(uid)}"
}

@Composable
fun ChatNovaApp() {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        ChatNovaTheme {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(user.uid) {
            AuthenticatedChatNovaRoot(
                uid = user.uid,
                displayName = user.displayName ?: "ChatNova User",
                email = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedChatNovaRoot(
    uid: String,
    displayName: String,
    email: String?
) {
    val context = LocalContext.current
    val chatViewModel: ChatNovaViewModel = viewModel(
        factory = ChatNovaViewModel.provideFactory(context, uid, displayName, email)
    )
    val novaAiViewModel: NovaAiViewModel = viewModel(
        factory = NovaAiViewModel.provideFactory()
    )

    val settings by chatViewModel.settings.collectAsStateWithLifecycle()
    val hasPin by chatViewModel.hasPin.collectAsStateWithLifecycle()
    val biometricEnabled by chatViewModel.biometricEnabled.collectAsStateWithLifecycle()
    val lockedChatIds by chatViewModel.lockedChatIds.collectAsStateWithLifecycle()
    val bannerMessage by chatViewModel.bannerMessage.collectAsStateWithLifecycle()
    val callsState by chatViewModel.callsState.collectAsStateWithLifecycle()

    var appUnlockedThisSession by remember(uid) { mutableStateOf(false) }
    var unlockedChatIdsThisSession by remember(uid) { mutableStateOf(setOf<String>()) }

    ChatNovaTheme(
        themeMode = settings.themeMode,
        accentPreset = settings.accentPreset,
        themePreset = settings.themePreset,
        fontScale = settings.fontScale.toFloat().coerceIn(0.85f, 1.35f)
    ) {
        val colors = LocalChatNovaColors.current

        if ((hasPin || biometricEnabled) && !appUnlockedThisSession) {
            AppLockGateScreen(
                hasPin = hasPin,
                biometricEnabled = biometricEnabled,
                onVerifyPin = { pin -> chatViewModel.prefs.verifyPin(uid, pin) },
                onUnlocked = { appUnlockedThisSession = true }
            )
            return@ChatNovaTheme
        }

        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(bannerMessage) {
            val msg = bannerMessage
            if (!msg.isNullOrBlank()) {
                snackbarHostState.showSnackbar(msg)
                chatViewModel.clearBanner()
            }
        }

        val incomingCall = (callsState as? UiState.Success)?.data?.firstOrNull {
            it.calleeId == uid && it.status == "RINGING"
        }

        Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeDashboardScreen(
                        viewModel = chatViewModel,
                        onOpenChat = { id -> navController.navigate(Routes.chat(id)) },
                        onOpenNewChat = { navController.navigate(Routes.NEW_CHAT) },
                        onOpenNewGroup = { navController.navigate(Routes.NEW_GROUP) },
                        onOpenContactDiscovery = { navController.navigate(Routes.CONTACT_DISCOVERY) },
                        onOpenStatusCreator = { navController.navigate(Routes.STATUS_CREATOR) },
                        onOpenTextStatusEditor = { navController.navigate(Routes.TEXT_STATUS_EDITOR) },
                        onOpenStatusPrivacy = { navController.navigate(Routes.STATUS_PRIVACY) },
                        onOpenStatusViewer = { id -> navController.navigate(Routes.statusViewer(id)) },
                        onOpenCommunityDetail = { id -> navController.navigate(Routes.communityDetail(id)) },
                        onOpenCallScreen = { id -> navController.navigate(Routes.call(id)) },
                        onOpenNovaAi = { navController.navigate(Routes.NOVA_AI) },
                        onOpenSearch = { navController.navigate(Routes.SEARCH) },
                        onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                        onOpenProfile = { navController.navigate(Routes.PROFILE) },
                        onOpenPeerProfile = { pUid -> navController.navigate(Routes.otherProfile(pUid)) },
                        onOpenSettingsRoute = { sub ->
                            when (sub) {
                                "privacy" -> navController.navigate(Routes.PRIVACY)
                                "security" -> navController.navigate(Routes.SECURITY)
                                "appearance" -> navController.navigate(Routes.APPEARANCE)
                                "vault" -> navController.navigate(Routes.VAULT)
                                "scheduled" -> navController.navigate(Routes.SCHEDULED)
                                "devices" -> navController.navigate(Routes.DEVICES)
                                "blocked_users" -> navController.navigate(Routes.BLOCKED_USERS)
                                "storage_usage" -> navController.navigate(Routes.STORAGE_USAGE)
                                "notification_settings" -> navController.navigate(Routes.NOTIFICATION_SETTINGS)
                                "help" -> navController.navigate(Routes.HELP)
                                "profile" -> navController.navigate(Routes.PROFILE)
                            }
                        },
                        onSignOut = {}
                    )
                }

                composable(
                    route = Routes.CHAT,
                    arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                ) { backStack ->
                    val chatId = Uri.decode(backStack.arguments?.getString("chatId").orEmpty())
                    val requiresUnlock = chatId in lockedChatIds && chatId !in unlockedChatIdsThisSession && (hasPin || biometricEnabled)
                    if (requiresUnlock) {
                        AppLockGateScreen(
                            hasPin = hasPin,
                            biometricEnabled = biometricEnabled,
                            onVerifyPin = { pin -> chatViewModel.prefs.verifyPin(uid, pin) },
                            onUnlocked = { unlockedChatIdsThisSession = unlockedChatIdsThisSession + chatId }
                        )
                    } else {
                        ConversationScreen(
                            chatId = chatId,
                            viewModel = chatViewModel,
                            novaAiViewModel = novaAiViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenGroupInfo = { id -> navController.navigate(Routes.groupInfo(id)) },
                            onOpenPeerProfile = { pUid -> navController.navigate(Routes.otherProfile(pUid)) },
                            onOpenCallScreen = { id -> navController.navigate(Routes.call(id)) }
                        )
                    }
                }

                composable(Routes.NEW_CHAT) {
                    NewChatScreen(
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() },
                        onChatOpened = { id ->
                            navController.popBackStack()
                            navController.navigate(Routes.chat(id))
                        },
                        onOpenContactDiscovery = { navController.navigate(Routes.CONTACT_DISCOVERY) },
                        onOpenNewGroup = { navController.navigate(Routes.NEW_GROUP) }
                    )
                }

                composable(Routes.NEW_GROUP) {
                    NewGroupScreen(
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() },
                        onGroupCreated = { id ->
                            navController.popBackStack()
                            navController.navigate(Routes.chat(id))
                        }
                    )
                }

                composable(
                    route = Routes.GROUP_INFO,
                    arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                ) { backStack ->
                    val chatId = Uri.decode(backStack.arguments?.getString("chatId").orEmpty())
                    GroupInfoScreen(
                        chatId = chatId,
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.CONTACT_DISCOVERY) {
                    ContactDiscoveryScreen(
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() },
                        onChatOpened = { id ->
                            navController.popBackStack()
                            navController.navigate(Routes.chat(id))
                        }
                    )
                }

                composable(Routes.STATUS_CREATOR) {
                    StatusCreatorScreen(
                        viewModel = chatViewModel,
                        onOpenTextStatusEditor = {
                            navController.popBackStack()
                            navController.navigate(Routes.TEXT_STATUS_EDITOR)
                        },
                        onOpenStatusPrivacy = { navController.navigate(Routes.STATUS_PRIVACY) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.TEXT_STATUS_EDITOR) {
                    TextStatusEditorScreen(
                        viewModel = chatViewModel,
                        onOpenStatusPrivacy = { navController.navigate(Routes.STATUS_PRIVACY) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.STATUS_PRIVACY) {
                    StatusPrivacyScreen(
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.STATUS_VIEWER,
                    arguments = listOf(navArgument("statusId") { type = NavType.StringType })
                ) { backStack ->
                    val statusId = Uri.decode(backStack.arguments?.getString("statusId").orEmpty())
                    StatusViewerScreen(
                        statusId = statusId,
                        viewModel = chatViewModel,
                        onOpenChat = { id ->
                            navController.popBackStack()
                            navController.navigate(Routes.chat(id))
                        },
                        onOpenPeerProfile = { pUid -> navController.navigate(Routes.otherProfile(pUid)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.COMMUNITY_DETAIL,
                    arguments = listOf(navArgument("communityId") { type = NavType.StringType })
                ) { backStack ->
                    val communityId = Uri.decode(backStack.arguments?.getString("communityId").orEmpty())
                    CommunityDetailScreen(communityId = communityId, viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(
                    route = Routes.CALL,
                    arguments = listOf(navArgument("callId") { type = NavType.StringType })
                ) { backStack ->
                    val callId = Uri.decode(backStack.arguments?.getString("callId").orEmpty())
                    CallScreen(callId = callId, viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.NOVA_AI) {
                    NovaAiScreen(viewModel = chatViewModel, novaAiViewModel = novaAiViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.SEARCH) {
                    GlobalSearchScreen(
                        viewModel = chatViewModel,
                        novaAiViewModel = novaAiViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenChat = { id -> navController.navigate(Routes.chat(id)) },
                        onOpenCommunity = { id -> navController.navigate(Routes.communityDetail(id)) }
                    )
                }

                composable(Routes.NOTIFICATIONS) {
                    NotificationsScreen(
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenChat = { id -> navController.navigate(Routes.chat(id)) }
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() },
                        onNavigateSubScreen = { sub ->
                            when (sub) {
                                "privacy" -> navController.navigate(Routes.PRIVACY)
                                "security" -> navController.navigate(Routes.SECURITY)
                                "appearance" -> navController.navigate(Routes.APPEARANCE)
                                "vault" -> navController.navigate(Routes.VAULT)
                                "scheduled" -> navController.navigate(Routes.SCHEDULED)
                                "devices" -> navController.navigate(Routes.DEVICES)
                                "blocked_users" -> navController.navigate(Routes.BLOCKED_USERS)
                                "storage_usage" -> navController.navigate(Routes.STORAGE_USAGE)
                                "notification_settings" -> navController.navigate(Routes.NOTIFICATION_SETTINGS)
                                "help" -> navController.navigate(Routes.HELP)
                            }
                        },
                        onOpenPhotoViewer = { targetUid -> navController.navigate(Routes.photoViewer(targetUid)) },
                        onSignOut = {}
                    )
                }

                composable(
                    route = Routes.OTHER_PROFILE,
                    arguments = listOf(navArgument("uid") { type = NavType.StringType })
                ) { backStack ->
                    val peerUid = Uri.decode(backStack.arguments?.getString("uid").orEmpty())
                    OtherUserProfileScreen(
                        peerUid = peerUid,
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenChat = { id ->
                            navController.popBackStack()
                            navController.navigate(Routes.chat(id))
                        },
                        onOpenCallScreen = { callId -> navController.navigate(Routes.call(callId)) },
                        onOpenPhotoViewer = { targetUid -> navController.navigate(Routes.photoViewer(targetUid)) }
                    )
                }

                composable(
                    route = Routes.PHOTO_VIEWER,
                    arguments = listOf(navArgument("uid") { type = NavType.StringType })
                ) { backStack ->
                    val targetUid = Uri.decode(backStack.arguments?.getString("uid").orEmpty())
                    ProfilePictureViewerScreen(
                        uid = targetUid,
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PRIVACY) {
                    PrivacySettingsScreen(
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenBlockedUsers = { navController.navigate(Routes.BLOCKED_USERS) }
                    )
                }

                composable(Routes.SECURITY) {
                    SecuritySettingsScreen(
                        viewModel = chatViewModel,
                        onBack = { navController.popBackStack() },
                        onAccountDeleted = { Firebase.auth.signOut() }
                    )
                }

                composable(Routes.APPEARANCE) {
                    StorageAndAppearanceScreen(viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.VAULT) {
                    PrivateVaultScreen(viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.SCHEDULED) {
                    ScheduledMessagesScreen(viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.DEVICES) {
                    LinkedDevicesScreen(viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.BLOCKED_USERS) {
                    BlockedUsersScreen(viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.STORAGE_USAGE) {
                    StorageUsageScreen(viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.NOTIFICATION_SETTINGS) {
                    NotificationSettingsScreen(viewModel = chatViewModel, onBack = { navController.popBackStack() })
                }

                composable(Routes.HELP) {
                    HelpAndAboutScreen(onBack = { navController.popBackStack() })
                }
            }

            if (incomingCall != null) {
                Surface(
                    color = colors.surfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .fillMaxWidth()
                        .clickable { navController.navigate(Routes.call(incomingCall.id)) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Call, null, tint = colors.accent)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Incoming ${incomingCall.callType.lowercase()} call from ${incomingCall.callerName}",
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        IconButton(onClick = { chatViewModel.endCall(incomingCall.id, "DECLINED", 0L) }) {
                            Icon(Icons.Filled.CallEnd, "Decline", tint = colors.danger)
                        }
                        Button(
                            onClick = {
                                chatViewModel.answerCall(incomingCall)
                                navController.navigate(Routes.call(incomingCall.id))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                        ) { Text("Answer") }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 78.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.surfaceElevated,
                    contentColor = colors.textPrimary,
                    actionColor = colors.accent
                )
            }
        }
    }
}
