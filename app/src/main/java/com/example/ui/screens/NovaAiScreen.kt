package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.viewmodel.ChatNovaViewModel
import com.example.ui.viewmodel.NovaAiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaAiScreen(
    viewModel: ChatNovaViewModel,
    novaAiViewModel: NovaAiViewModel,
    onBack: () -> Unit
) {
    val colors = LocalChatNovaColors.current
    val turns by novaAiViewModel.turns.collectAsStateWithLifecycle()
    val streamState by novaAiViewModel.streamingState.collectAsStateWithLifecycle()
    val toolState by novaAiViewModel.toolState.collectAsStateWithLifecycle()
    val stickerState by novaAiViewModel.stickerState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()

    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Chat, 1 = Tools, 2 = Stickers
    var promptInput by remember { mutableStateOf("") }
    var toolInput by remember { mutableStateOf("") }
    var targetLang by remember { mutableStateOf("Spanish") }
    var stickerPrompt by remember { mutableStateOf("") }

    val chats = (chatsState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = colors.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Nova AI Assistant", color = colors.textPrimary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("nova_ai_back_button")) {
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
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Privacy Banner
            Surface(
                color = colors.accent.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "On-demand AI privacy: private chats are only shared with Gemini when you explicitly submit them.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("AI Chat", "Smart Tools", "AI Stickers").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedMode == idx,
                        onClick = { selectedMode = idx },
                        label = { Text(label) }
                    )
                }
            }

            when (selectedMode) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(turns, key = { it.id }) { turn ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (turn.isUser) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Surface(
                                    color = if (turn.isUser) colors.outgoingBubble else colors.surfaceElevated,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.widthIn(max = 310.dp)
                                ) {
                                    Text(
                                        text = turn.text.ifBlank { if (streamState is UiState.Loading) "Thinking..." else "" },
                                        color = colors.textPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            placeholder = { Text("Ask Nova AI anything...") },
                            modifier = Modifier.weight(1f).testTag("nova_ai_prompt_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable {
                                    if (promptInput.isNotBlank()) {
                                        novaAiViewModel.sendAssistantMessage(promptInput)
                                        promptInput = ""
                                    }
                                }
                                .testTag("nova_ai_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, "Send to Nova AI", tint = colors.onAccent)
                        }
                    }
                }

                1 -> {
                    Column(
                        modifier = Modifier.weight(1f).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = toolInput,
                            onValueChange = { toolInput = it },
                            label = { Text("Message text or natural language search query") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Spanish", "French", "Arabic", "Urdu", "Japanese", "German").forEach { lang ->
                                FilterChip(
                                    selected = targetLang == lang,
                                    onClick = { targetLang = lang },
                                    label = { Text(lang) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { if (toolInput.isNotBlank()) novaAiViewModel.translateMessage(toolInput, targetLang) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                            ) { Text("Translate") }
                            OutlinedButton(
                                onClick = {
                                    if (toolInput.isNotBlank()) {
                                        novaAiViewModel.rewriteDraft(toolInput, "Fix grammar and make warm & clear") {
                                            toolInput = it
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Fix & Polish", color = colors.accent) }
                        }
                        Button(
                            onClick = {
                                val corpus = chats.map { "${it.title}: ${viewModel.resolveChatPreview(it)}" }
                                if (toolInput.isNotBlank()) novaAiViewModel.naturalLanguageSearch(toolInput, corpus)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceElevated, contentColor = colors.accent)
                        ) { Text("Search My Chats with AI") }

                        when (val st = toolState) {
                            is UiState.Loading -> CircularProgressIndicator(color = colors.accent)
                            is UiState.Success -> Surface(
                                color = colors.surfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(st.data, color = colors.textPrimary, modifier = Modifier.padding(14.dp))
                            }
                            is UiState.Error -> Text(st.message, color = colors.danger)
                            null -> {}
                        }
                    }
                }

                2 -> {
                    Column(
                        modifier = Modifier.weight(1f).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Create Custom ChatNova Stickers", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = stickerPrompt,
                            onValueChange = { stickerPrompt = it },
                            label = { Text("Describe your sticker idea") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { if (stickerPrompt.isNotBlank()) novaAiViewModel.generateSticker(stickerPrompt) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                        ) { Text("Generate AI Sticker", fontWeight = FontWeight.Bold) }

                        when (val st = stickerState) {
                            is UiState.Loading -> CircularProgressIndicator(color = colors.accent)
                            is UiState.Success -> Image(
                                bitmap = st.data.asImageBitmap(),
                                contentDescription = "AI Generated Sticker",
                                modifier = Modifier.size(220.dp).clip(RoundedCornerShape(20.dp))
                            )
                            is UiState.Error -> Text(st.message, color = colors.danger)
                            null -> {}
                        }
                    }
                }
            }
        }
    }
}
