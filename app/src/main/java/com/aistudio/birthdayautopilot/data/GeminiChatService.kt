package com.aistudio.birthdayautopilot.data

import android.util.Log
import com.aistudio.birthdayautopilot.domain.ChatMessage
import com.aistudio.birthdayautopilot.domain.ChatRole
import com.aistudio.birthdayautopilot.domain.GeminiChatModel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiChatService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ChatReplyResult(
    val text: String,
    val modelUsed: GeminiChatModel,
    val usedFallback: Boolean,
)

class GeminiChatService {
    private fun thinkingLevelFor(model: GeminiChatModel): ThinkingLevel = when (model) {
        GeminiChatModel.CARBON -> ThinkingLevel.MEDIUM
        GeminiChatModel.NEON -> ThinkingLevel.LOW
        GeminiChatModel.HELIUM -> ThinkingLevel.LOW
        GeminiChatModel.FLASH_LITE -> ThinkingLevel.MINIMAL
    }

    private fun createModel(
        model: GeminiChatModel,
        systemInstruction: String,
    ): GenerativeModel {
        val instructionContent = systemInstruction.trim()
            .takeIf { it.isNotEmpty() }
            ?.let { text -> content("system") { text(text) } }

        return Firebase.ai.generativeModel(
            modelName = model.modelId,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(model)
                }
            },
            systemInstruction = instructionContent,
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { phrase -> phrase in msg }
        }
        return false
    }

    internal fun toHistoryContent(messages: List<ChatMessage>): List<Content> =
        messages
            .filter { !it.isError && !it.isStreaming && it.text.isNotBlank() }
            .map { msg ->
                val role = if (msg.role == ChatRole.USER) "user" else "model"
                content(role) { text(msg.text) }
            }

    suspend fun sendMessageStreaming(
        history: List<ChatMessage>,
        userMessage: String,
        selectedModel: GeminiChatModel,
        systemInstruction: String,
        onPartialText: (accumulatedText: String, activeModel: GeminiChatModel) -> Unit,
    ): Result<ChatReplyResult> {
        val trimmed = userMessage.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Type a message first."))
        }
        val historyContents = toHistoryContent(history)

        suspend fun streamFrom(model: GeminiChatModel): String {
            val genModel = createModel(model, systemInstruction)
            val chat = genModel.startChat(history = historyContents)
            val buffer = StringBuilder()
            chat.sendMessageStream(trimmed).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString(), model)
                }
            }
            return buffer.toString().trim()
        }

        return try {
            val primaryText = withTimeout(PRIMARY_TIMEOUT_MS) { streamFrom(selectedModel) }
            if (primaryText.isBlank()) {
                Result.failure(IllegalStateException("${selectedModel.label} returned an empty response."))
            } else {
                Result.success(ChatReplyResult(primaryText, selectedModel, usedFallback = false))
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (selectedModel == GeminiChatModel.FLASH_LITE) {
                Log.e(TAG, "Flash-Lite timed out", e)
                return Result.failure(IllegalStateException("Chat response timed out. Please try again."))
            }
            Log.w(TAG, "${selectedModel.modelId} timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to Flash-Lite", e)
            runFallback(GeminiChatModel.FLASH_LITE) { streamFrom(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (selectedModel != GeminiChatModel.FLASH_LITE && isTransientFailure(e)) {
                Log.w(TAG, "${selectedModel.modelId} hit transient error; falling back to Flash-Lite", e)
                runFallback(GeminiChatModel.FLASH_LITE) { streamFrom(it) }
            } else {
                Log.e(TAG, "Chat generation failed on ${selectedModel.modelId}", e)
                Result.failure(e)
            }
        }
    }

    private suspend fun runFallback(
        fallbackModel: GeminiChatModel,
        streamBlock: suspend (GeminiChatModel) -> String,
    ): Result<ChatReplyResult> = try {
        val text = withTimeout(FALLBACK_TIMEOUT_MS) { streamBlock(fallbackModel) }
        if (text.isBlank()) {
            Result.failure(IllegalStateException("Model returned an empty response."))
        } else {
            Result.success(ChatReplyResult(text, fallbackModel, usedFallback = true))
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Fallback chat model timed out", e)
        Result.failure(IllegalStateException("Chat response timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Fallback chat model failed", e)
        Result.failure(e)
    }
}
