package com.example.data.repository

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class NovaAiRepository {
    private val textModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    private val smartRepliesModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "replies" to Schema.array(
                    items = Schema.string(description = "A concise smart reply option"),
                    description = "3 context-aware short replies"
                ),
                "detectedLanguage" to Schema.string(description = "Detected primary language name")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val rewriteModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "rewrittenText" to Schema.string(description = "The improved message text"),
                "notes" to Schema.string(description = "Brief explanation of changes made")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val searchModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "answer" to Schema.string(description = "Direct answer to the user's natural language search query"),
                "matchedSnippets" to Schema.array(
                    items = Schema.string(description = "Relevant message snippet matching the search")
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val stickerImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    fun streamAssistantReply(
        historyPairs: List<Pair<String, String>>,
        userPrompt: String
    ): Flow<String> = flow {
        val chat = textModel.startChat(
            history = listOf(
                content("user") { text("You are Nova AI, the helpful, concise, privacy-respecting AI assistant inside ChatNova.") },
                content("model") { text("Understood! I'm Nova AI, ready to help with messaging, writing, summaries, translations, and ideas.") }
            ) + historyPairs.flatMap { (role, msg) ->
                listOf(content(role) { text(msg) })
            }
        )
        val accumulated = StringBuilder()
        withTimeout(60_000L) {
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val part = chunk.text.orEmpty()
                if (part.isNotEmpty()) {
                    accumulated.append(part)
                    emit(accumulated.toString())
                }
            }
        }
    }

    suspend fun generateSmartReplies(recentMessages: List<String>, funnyMode: Boolean = false): Result<Pair<List<String>, String>> {
        return try {
            val tone = if (funnyMode) "witty, playful, and funny" else "natural, helpful, and conversational"
            val prompt = buildString {
                appendLine("Generate 3 short $tone reply suggestions (max 12 words each) for the last message in this chat, and detect the language:")
                recentMessages.takeLast(8).forEach { appendLine("- $it") }
            }
            val response = withTimeout(60_000L) {
                smartRepliesModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Nova AI returned an empty response.")
            val json = JSONObject(raw)
            val arr = json.getJSONArray("replies")
            val list = (0 until arr.length()).map { arr.getString(it) }
            val lang = json.optString("detectedLanguage", "English")
            Result.success(list to lang)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Smart replies timed out", e)
            Result.failure(Exception("Nova AI timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Smart replies failed", e)
            Result.failure(e)
        }
    }

    suspend fun rewriteMessage(draft: String, instruction: String): Result<Pair<String, String>> {
        return try {
            val prompt = "Rewrite the following message according to this instruction: '$instruction'.\n\nMessage:\n$draft"
            val response = withTimeout(60_000L) {
                rewriteModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Nova AI returned an empty response.")
            val json = JSONObject(raw)
            Result.success(json.getString("rewrittenText") to json.optString("notes", ""))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Rewrite timed out", e)
            Result.failure(Exception("Nova AI timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Rewrite failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateText(text: String, targetLanguage: String): Result<String> {
        return try {
            val response = withTimeout(60_000L) {
                textModel.generateContent("Translate the following message into $targetLanguage. Return only the translated text:\n\n$text")
            }
            val out = response.text?.trim()
            if (out.isNullOrBlank()) Result.failure(IllegalStateException("Empty translation returned."))
            else Result.success(out)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Translation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(e)
        }
    }

    suspend fun summarizeConversation(title: String, messages: List<String>): Result<String> {
        return try {
            val transcript = messages.takeLast(40).joinToString("\n")
            val prompt = "Summarize the key points, decisions, and action items from the conversation '$title' in clear bullet points:\n\n$transcript"
            val response = withTimeout(60_000L) {
                textModel.generateContent(prompt)
            }
            val out = response.text?.trim()
            if (out.isNullOrBlank()) Result.failure(IllegalStateException("Empty summary returned."))
            else Result.success(out)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Summarization timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Summarization failed", e)
            Result.failure(e)
        }
    }

    suspend fun explainMessage(messageText: String): Result<String> {
        return try {
            val response = withTimeout(60_000L) {
                textModel.generateContent("Explain the meaning, tone, and any idioms or technical terms in this message clearly and concisely:\n\n$messageText")
            }
            val out = response.text?.trim()
            if (out.isNullOrBlank()) Result.failure(IllegalStateException("Empty explanation returned."))
            else Result.success(out)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Explanation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Explain failed", e)
            Result.failure(e)
        }
    }

    suspend fun transcribeVoiceNote(audioBase64: String): Result<String> {
        return try {
            val bytes = Base64.decode(audioBase64, Base64.NO_WRAP)
            val response = withTimeout(60_000L) {
                textModel.generateContent(
                    content {
                        inlineData(bytes, "audio/mp4")
                        text("Transcribe this voice message verbatim. If unclear, note the spoken words cleanly.")
                    }
                )
            }
            val out = response.text?.trim()
            if (out.isNullOrBlank()) Result.failure(IllegalStateException("No speech detected in audio."))
            else Result.success(out)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Transcription timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice transcription failed", e)
            Result.failure(e)
        }
    }

    suspend fun naturalLanguageSearch(query: String, messageCorpus: List<String>): Result<Pair<String, List<String>>> {
        return try {
            val corpus = messageCorpus.take(80).joinToString("\n")
            val prompt = "User search query: \"$query\"\n\nMessages:\n$corpus\n\nAnswer the user's question based strictly on these messages and list matching snippets."
            val response = withTimeout(60_000L) {
                searchModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Empty search response.")
            val json = JSONObject(raw)
            val answer = json.getString("answer")
            val arr = json.getJSONArray("matchedSnippets")
            val snippets = (0 until arr.length()).map { arr.getString(it) }
            Result.success(answer to snippets)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("AI search timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI search failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSticker(promptText: String): Result<Bitmap> {
        return try {
            val response = withTimeout(60_000L) {
                stickerImageModel.generateContent(
                    "Design a bold, expressive, high-contrast chat sticker illustration on a clean dark charcoal background: $promptText"
                )
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
            if (bitmap != null) Result.success(bitmap)
            else Result.failure(IllegalStateException("No sticker image returned by Nova AI."))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Sticker generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Sticker generation failed", e)
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "NovaAiRepo"
    }
}
