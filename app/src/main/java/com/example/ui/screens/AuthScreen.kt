package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.core.BiometricHelper
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.ui.components.ChatNovaBrandHeader
import com.example.ui.components.ChatNovaLogoMark
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showSplash by remember { mutableStateOf(true) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var selectedLang by remember { mutableStateOf("English") }
    var showLangMenu by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(550L)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                showSplash = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                showSplash = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF040E08), Color(0xFF060807), Color(0xFF041009))
                )
            )
            .safeDrawingPadding()
            .imePadding()
    ) {
        // Neon emerald aura & wave ribbons matching ChatNova theme
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.accent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.22f),
                    radius = w * 0.62f
                ),
                center = Offset(w * 0.5f, h * 0.22f),
                radius = w * 0.62f
            )

            val midWave = Path().apply {
                moveTo(0f, h * 0.36f)
                cubicTo(w * 0.32f, h * 0.44f, w * 0.68f, h * 0.27f, w, h * 0.35f)
            }
            drawPath(
                path = midWave,
                color = colors.accent.copy(alpha = 0.24f),
                style = Stroke(width = 18f)
            )
            drawPath(
                path = midWave,
                color = colors.accent.copy(alpha = 0.55f),
                style = Stroke(width = 4f)
            )

            val bottomWave = Path().apply {
                moveTo(0f, h * 0.93f)
                cubicTo(w * 0.3f, h * 0.87f, w * 0.72f, h * 0.98f, w, h * 0.91f)
            }
            drawPath(
                path = bottomWave,
                color = colors.accent.copy(alpha = 0.28f),
                style = Stroke(width = 22f)
            )
            drawPath(
                path = bottomWave,
                color = colors.accent.copy(alpha = 0.55f),
                style = Stroke(width = 3f)
            )
        }

        if (!showSplash) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 74.dp, top = 46.dp).size(30.dp).alpha(0.18f)
            )
            Icon(
                imageVector = Icons.Filled.Group,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 26.dp, top = 112.dp).size(34.dp).alpha(0.16f)
            )
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 44.dp, top = 192.dp).size(32.dp).alpha(0.16f)
            )
            Icon(
                imageVector = Icons.Filled.Call,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 30.dp, top = 118.dp).size(32.dp).alpha(0.16f)
            )
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 44.dp, top = 190.dp).size(32.dp).alpha(0.16f)
            )
        }

        if (showSplash) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ChatNovaLogoMark(size = 92.dp)
                Spacer(Modifier.height(18.dp))
                ChatNovaBrandHeader(logoSize = 0.dp, fontSizeSp = 32f)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Connect Beyond Messages.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        } else {
            AnimatedVisibility(visible = true, enter = fadeIn()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top right language pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box {
                            Surface(
                                color = colors.surfaceElevated.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, colors.divider),
                                modifier = Modifier
                                    .clickable { showLangMenu = true }
                                    .testTag("login_language_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Language, "Language", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(selectedLang, color = colors.textPrimary, style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Filled.KeyboardArrowDown, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                            DropdownMenu(
                                expanded = showLangMenu,
                                onDismissRequest = { showLangMenu = false },
                                containerColor = colors.surfaceElevated
                            ) {
                                listOf("English", "Urdu", "Arabic", "Spanish", "French").forEach { lang ->
                                    DropdownMenuItem(
                                        text = { Text(lang, color = colors.textPrimary) },
                                        onClick = { selectedLang = lang; showLangMenu = false }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(36.dp))

                    // Glowing Logo + Title + Tagline
                    ChatNovaLogoMark(size = 96.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Bold)) { append("Chat") }
                            withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Bold)) { append("Nova") }
                        },
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 38.sp
                    )
                    Text(
                        text = "Connect Beyond Messages.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )

                    Spacer(Modifier.height(42.dp))

                    Column(
                        modifier = Modifier
                            .widthIn(max = 440.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = Color(0xFF101614).copy(alpha = 0.92f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color(0xFF23302A)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Welcome to ChatNova",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Sign in securely with your Google account to start encrypted messaging, voice notes, and status updates.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(Modifier.height(24.dp))

                                // Exclusive Google Sign-In Button
                                Button(
                                    onClick = {
                                        authError = null
                                        isSigningIn = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                isSigningIn = false
                                                onAuthSuccess()
                                            },
                                            onAuthError = { msg ->
                                                isSigningIn = false
                                                authError = msg
                                            },
                                            scope = scope,
                                            onAuthCancelled = { isSigningIn = false }
                                        )
                                    },
                                    enabled = !isSigningIn,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent,
                                        disabledContainerColor = colors.accent.copy(alpha = 0.65f),
                                        disabledContentColor = colors.onAccent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = colors.onAccent,
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = "Signing in...",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color.White),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "G",
                                                color = Color(0xFF4285F4),
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 16.sp
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = "Sign in with Google",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(Modifier.height(16.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Protected by End-to-End Encryption",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }

                                if (authError != null) {
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = authError ?: "",
                                        color = colors.danger,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(26.dp))

                        // Legal footer
                        Text(
                            text = "By continuing, you agree to our",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Row(horizontalArrangement = Arrangement.Center) {
                            Text(
                                text = "Terms of Service",
                                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                                color = colors.accent,
                                modifier = Modifier
                                    .clickable { showLegalDialog = "Terms of Service" }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            Text(
                                text = "and",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            Text(
                                text = "Privacy Policy",
                                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                                color = colors.accent,
                                modifier = Modifier
                                    .clickable { showLegalDialog = "Privacy Policy" }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    showLegalDialog?.let { title ->
        AlertDialog(
            onDismissRequest = { showLegalDialog = null },
            containerColor = colors.surfaceElevated,
            title = { Text(title, color = colors.accent, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = if (title == "Privacy Policy") {
                        "ChatNova uses ECDH P-256 + AES-256-GCM end-to-end encryption for 1:1 and group chats, stores private records in owner-only Firestore subcollections, and hashes phone numbers with keyed SHA-256 before matching contacts."
                    } else {
                        "By using ChatNova, you agree to communicate respectfully, protect your account credentials and PIN, and refrain from spam or abuse. You may export or delete your account data anytime in Settings."
                    },
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { showLegalDialog = null }) { Text("Close", color = colors.accent) } }
        )
    }
}


@Composable
fun AppLockGateScreen(
    hasPin: Boolean,
    biometricEnabled: Boolean,
    onVerifyPin: suspend (String) -> Boolean,
    onUnlocked: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && BiometricHelper.isBiometricAvailable(context)) {
            BiometricHelper.authenticate(
                context = context,
                title = "Unlock ChatNova",
                subtitle = "Authenticate to access your messages",
                onSuccess = onUnlocked,
                onError = { errorMsg = it }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 400.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "App Locked",
                    tint = colors.accent,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("ChatNova Locked", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Verify with your PIN or biometrics to continue.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            if (hasPin) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6) pinInput = it },
                    label = { Text("Enter Security PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.divider,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("app_lock_pin_input")
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        scope.launch {
                            if (onVerifyPin(pinInput)) onUnlocked()
                            else {
                                errorMsg = "Incorrect PIN. Try again."
                                pinInput = ""
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("app_lock_unlock_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Unlock with PIN", fontWeight = FontWeight.Bold) }
            }

            if (biometricEnabled) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        BiometricHelper.authenticate(
                            context = context,
                            title = "Unlock ChatNova",
                            subtitle = "Use fingerprint or device credential",
                            onSuccess = onUnlocked,
                            onError = { errorMsg = it }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = colors.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Use Biometrics", color = colors.accent)
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(12.dp))
                Text(errorMsg ?: "", color = colors.danger, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
