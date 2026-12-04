package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.ChatNovaAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SkeletonChatRow
import com.example.ui.components.formatCallDuration
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import kotlinx.coroutines.delay
import org.webrtc.SurfaceViewRenderer

@Composable
fun CallsTabContent(
    viewModel: ChatNovaViewModel,
    onOpenCallScreen: (String) -> Unit
) {
    val colors = LocalChatNovaColors.current
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val usersState by viewModel.discoverableUsers.collectAsStateWithLifecycle()
    val uid = viewModel.currentUserId
    val users = (usersState as? UiState.Success)?.data.orEmpty().filter { it.userId != uid }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (users.isNotEmpty()) {
            item {
                Text("Quick Start Call", style = MaterialTheme.typography.labelLarge, color = colors.accent)
            }
            items(users.take(5), key = { "quick_${it.userId}" }) { user ->
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChatNovaAvatar(user.displayName, user.photoBase64, user.avatarHue, size = 44.dp, online = user.online)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text("@${user.username}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }
                        IconButton(onClick = {
                            viewModel.startCall(user.userId, user.displayName, isVideo = false, onCallStarted = onOpenCallScreen)
                        }) {
                            Icon(Icons.Filled.Call, "Audio call ${user.displayName}", tint = colors.accent)
                        }
                        IconButton(onClick = {
                            viewModel.startCall(user.userId, user.displayName, isVideo = true, onCallStarted = onOpenCallScreen)
                        }) {
                            Icon(Icons.Filled.Videocam, "Video call ${user.displayName}", tint = colors.accent)
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Call History", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary, modifier = Modifier.padding(top = 6.dp))
        }

        when (val st = callsState) {
            is UiState.Loading -> items(3) { SkeletonChatRow() }
            is UiState.Error -> item {
                EmptyStateCard(Icons.Filled.Call, "Unable to load calls", st.message)
            }
            is UiState.Success -> {
                if (st.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Call,
                            title = "No call logs yet",
                            subtitle = "Start a WebRTC voice or video call from any direct conversation or contact above."
                        )
                    }
                } else {
                    items(st.data, key = { it.id }) { call ->
                        val outgoing = call.callerId == uid
                        val peerName = if (outgoing) call.calleeName else call.callerName
                        val peerId = if (outgoing) call.calleeId else call.callerId
                        val isVideo = call.callType == "VIDEO"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (call.status == "RINGING" || call.status == "ACTIVE") {
                                        onOpenCallScreen(call.id)
                                    } else {
                                        viewModel.startCall(peerId, peerName, isVideo, onOpenCallScreen)
                                    }
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatNovaAvatar(peerName, size = 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peerName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (outgoing) Icons.AutoMirrored.Filled.CallMade else Icons.AutoMirrored.Filled.CallReceived,
                                        contentDescription = null,
                                        tint = if (call.status == "MISSED" || call.status == "DECLINED") colors.danger else colors.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${call.status.lowercase().replaceFirstChar { it.uppercase() }} • ${formatTimestampShort(call.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                contentDescription = "Call back",
                                tint = colors.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CallScreen(
    callId: String,
    viewModel: ChatNovaViewModel,
    onBack: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val activeCall by viewModel.callManager.activeCall.collectAsStateWithLifecycle()
    val connState by viewModel.callManager.connectionState.collectAsStateWithLifecycle()
    val isMuted by viewModel.callManager.isMuted.collectAsStateWithLifecycle()
    val isSpeaker by viewModel.callManager.isSpeakerOn.collectAsStateWithLifecycle()
    val isCameraOn by viewModel.callManager.isCameraEnabled.collectAsStateWithLifecycle()

    val callDoc = activeCall ?: (callsState as? UiState.Success)?.data?.firstOrNull { it.id == callId }
    val uid = viewModel.currentUserId
    val isCaller = callDoc?.callerId == uid
    val peerName = if (isCaller) callDoc?.calleeName ?: "Connecting..." else callDoc?.callerName ?: "Incoming Call"
    val isVideo = callDoc?.callType == "VIDEO"

    val permsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    LaunchedEffect(Unit) {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) permsLauncher.launch(needed.toTypedArray())
    }

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(callDoc?.status) {
        if (callDoc?.status == "ACTIVE") {
            while (true) {
                delay(1000L)
                elapsedSeconds += 1
            }
        } else if (callDoc?.status in listOf("ENDED", "DECLINED", "MISSED")) {
            delay(500L)
            onBack()
        }
    }

    val remoteRendererRef = remember { mutableListOf<SurfaceViewRenderer>() }
    val localRendererRef = remember { mutableListOf<SurfaceViewRenderer>() }
    DisposableEffect(Unit) {
        onDispose {
            remoteRendererRef.forEach { runCatching { it.release() } }
            localRendererRef.forEach { runCatching { it.release() } }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF071B10), colors.background, Color(0xFF040605)))
            )
            .safeDrawingPadding()
    ) {
        if (isVideo) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).also { r ->
                        remoteRendererRef.add(r)
                        viewModel.callManager.attachRemoteRenderer(r)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(width = 110.dp, height = 154.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceElevated)
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).also { r ->
                            localRendererRef.add(r)
                            viewModel.callManager.attachLocalRenderer(r)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 24.dp)) {
                if (!isVideo) {
                    ChatNovaAvatar(peerName, size = 104.dp)
                    Spacer(Modifier.height(18.dp))
                }
                Text(peerName, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                val statusLabel = when {
                    callDoc?.status == "ACTIVE" -> formatCallDuration(elapsedSeconds)
                    callDoc?.status == "RINGING" && !isCaller -> "Incoming ${callDoc.callType.lowercase()} call..."
                    else -> "${callDoc?.status ?: "CONNECTING"} • WebRTC ($connState)"
                }
                Text(statusLabel, color = colors.accent, style = MaterialTheme.typography.bodyLarge)
            }

            if (callDoc?.status == "RINGING" && !isCaller) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = {
                            viewModel.endCall(callId, "DECLINED", 0L)
                            onBack()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = Color.White),
                        shape = CircleShape,
                        modifier = Modifier.size(68.dp).testTag("call_decline_button")
                    ) {
                        Icon(Icons.Filled.CallEnd, "Decline")
                    }
                    Button(
                        onClick = { viewModel.answerCall(callDoc) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        shape = CircleShape,
                        modifier = Modifier.size(68.dp).testTag("call_accept_button")
                    ) {
                        Icon(Icons.Filled.Call, "Accept")
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(colors.surface.copy(alpha = 0.88f))
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallControlButton(
                        icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = if (isMuted) "Unmute" else "Mute",
                        active = isMuted,
                        onClick = { viewModel.callManager.toggleMute() }
                    )
                    CallControlButton(
                        icon = Icons.Filled.VolumeUp,
                        label = "Speaker",
                        active = isSpeaker,
                        onClick = { viewModel.callManager.toggleSpeaker() }
                    )
                    if (isVideo) {
                        CallControlButton(
                            icon = if (isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            label = "Camera",
                            active = !isCameraOn,
                            onClick = { viewModel.callManager.toggleCamera() }
                        )
                        CallControlButton(
                            icon = Icons.Filled.Cameraswitch,
                            label = "Flip",
                            active = false,
                            onClick = { viewModel.callManager.switchCamera() }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(colors.danger)
                            .clickable {
                                viewModel.endCall(callId, "ENDED", elapsedSeconds)
                                onBack()
                            }
                            .testTag("call_end_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.CallEnd, "End call", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (active) colors.accent else colors.surfaceElevated)
        ) {
            Icon(icon, label, tint = if (active) colors.onAccent else colors.textPrimary)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}
