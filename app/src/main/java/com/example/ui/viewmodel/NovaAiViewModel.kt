package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UiState
import com.example.data.repository.NovaAiRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class NovaChatTurn(
    val id: String,
    val isUser: Boolean,
    val text: String
)

class NovaAiViewModel(
    private val aiRepo: NovaAiRepository = NovaAiRepository()
) : ViewModel() {

    private val _turns = MutableStateFlow<List<NovaChatTurn>>(
        listOf(
            NovaChatTurn(
                id = "welcome",
                isUser = false,
                text = "Hi, I'm Nova AI. Ask me to draft replies, translate messages, summarize conversations, or search your chats using natural language. Private messages are only analyzed when you explicitly send them here."
            )
        )
    )
    val turns: StateFlow<List<NovaChatTurn>> = _turns.asStateFlow()

    private val _streamingState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val streamingState: StateFlow<UiState<String>> = _streamingState.asStateFlow()

    private val _toolState = MutableStateFlow<UiState<String>?>(null)
    val toolState: StateFlow<UiState<String>?> = _toolState.asStateFlow()

    private val _smartReplies = MutableStateFlow<List<String>>(emptyList())
    val smartReplies: StateFlow<List<String>> = _smartReplies.asStateFlow()

    private val _detectedLang = MutableStateFlow<String?>(null)
    val detectedLang: StateFlow<String?> = _detectedLang.asStateFlow()

    private val _stickerState = MutableStateFlow<UiState<Bitmap>?>(null)
    val stickerState: StateFlow<UiState<Bitmap>?> = _stickerState.asStateFlow()

    fun sendAssistantMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val historyPairs = _turns.value.drop(1).map { (if (it.isUser) "user" else "model") to it.text }
        _turns.value = _turns.value + NovaChatTurn("u_${System.currentTimeMillis()}", true, clean)
        val replyId = "m_${System.currentTimeMillis()}"
        _turns.value = _turns.value + NovaChatTurn(replyId, false, "")
        _streamingState.value = UiState.Loading

        viewModelScope.launch {
            try {
                aiRepo.streamAssistantReply(historyPairs, clean)
                    .catch { err ->
                        if (err is CancellationException) throw err
                        Log.e(TAG, "Assistant stream failed", err)
                        _streamingState.value = UiState.Error(err.localizedMessage ?: "Nova AI error")
                    }
                    .collect { accumulated ->
                        _turns.value = _turns.value.map {
                            if (it.id == replyId) it.copy(text = accumulated) else it
                        }
                        _streamingState.value = UiState.Success(accumulated)
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant failed", e)
                _streamingState.value = UiState.Error(e.localizedMessage ?: "Nova AI failed")
            }
        }
    }

    fun fetchSmartReplies(recentMessages: List<String>, funny: Boolean = false) {
        viewModelScope.launch {
            _toolState.value = UiState.Loading
            aiRepo.generateSmartReplies(recentMessages, funny)
                .onSuccess { (replies, lang) ->
                    _smartReplies.value = replies
                    _detectedLang.value = lang
                    _toolState.value = UiState.Success("Detected language: $lang")
                }
                .onFailure {
                    _toolState.value = UiState.Error(it.localizedMessage ?: "Smart reply failed")
                }
        }
    }

    fun rewriteDraft(draft: String, instruction: String, onApply: (String) -> Unit) {
        viewModelScope.launch {
            _toolState.value = UiState.Loading
            aiRepo.rewriteMessage(draft, instruction)
                .onSuccess { (rewritten, notes) ->
                    onApply(rewritten)
                    _toolState.value = UiState.Success(notes.ifBlank { "Message rewritten" })
                }
                .onFailure {
                    _toolState.value = UiState.Error(it.localizedMessage ?: "Rewrite failed")
                }
        }
    }

    fun translateMessage(text: String, targetLang: String) {
        viewModelScope.launch {
            _toolState.value = UiState.Loading
            aiRepo.translateText(text, targetLang)
                .onSuccess { _toolState.value = UiState.Success("[$targetLang]\n$it") }
                .onFailure { _toolState.value = UiState.Error(it.localizedMessage ?: "Translation failed") }
        }
    }

    fun summarizeConversation(title: String, messages: List<String>) {
        viewModelScope.launch {
            _toolState.value = UiState.Loading
            aiRepo.summarizeConversation(title, messages)
                .onSuccess { _toolState.value = UiState.Success(it) }
                .onFailure { _toolState.value = UiState.Error(it.localizedMessage ?: "Summary failed") }
        }
    }

    fun explainMessage(text: String) {
        viewModelScope.launch {
            _toolState.value = UiState.Loading
            aiRepo.explainMessage(text)
                .onSuccess { _toolState.value = UiState.Success(it) }
                .onFailure { _toolState.value = UiState.Error(it.localizedMessage ?: "Explanation failed") }
        }
    }

    fun transcribeVoiceNote(audioBase64: String) {
        viewModelScope.launch {
            _toolState.value = UiState.Loading
            aiRepo.transcribeVoiceNote(audioBase64)
                .onSuccess { _toolState.value = UiState.Success("Transcript:\n$it") }
                .onFailure { _toolState.value = UiState.Error(it.localizedMessage ?: "Transcription failed") }
        }
    }

    fun naturalLanguageSearch(query: String, corpus: List<String>) {
        viewModelScope.launch {
            _toolState.value = UiState.Loading
            aiRepo.naturalLanguageSearch(query, corpus)
                .onSuccess { (answer, snippets) ->
                    val formatted = buildString {
                        appendLine(answer)
                        if (snippets.isNotEmpty()) {
                            appendLine()
                            appendLine("Relevant matches:")
                            snippets.forEach { appendLine("• $it") }
                        }
                    }.trim()
                    _toolState.value = UiState.Success(formatted)
                }
                .onFailure { _toolState.value = UiState.Error(it.localizedMessage ?: "AI Search failed") }
        }
    }

    fun generateSticker(prompt: String) {
        viewModelScope.launch {
            _stickerState.value = UiState.Loading
            aiRepo.generateSticker(prompt)
                .onSuccess { bmp -> _stickerState.value = UiState.Success(bmp) }
                .onFailure { err ->
                    _stickerState.value = UiState.Error(err.localizedMessage ?: "Sticker generation failed")
                }
        }
    }

    fun clearToolResult() {
        _toolState.value = null
    }

    fun clearStickerResult() {
        _stickerState.value = null
    }

    companion object {
        private const val TAG = "NovaAiVM"
        fun provideFactory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { NovaAiViewModel(NovaAiRepository()) }
        }
    }
}
