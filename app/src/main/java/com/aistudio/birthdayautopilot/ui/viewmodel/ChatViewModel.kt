package com.aistudio.birthdayautopilot.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.birthdayautopilot.data.GeminiChatService
import com.aistudio.birthdayautopilot.domain.AiPromptHelpers
import com.aistudio.birthdayautopilot.domain.ChatMessage
import com.aistudio.birthdayautopilot.domain.ChatPersona
import com.aistudio.birthdayautopilot.domain.ChatPersonas
import com.aistudio.birthdayautopilot.domain.ChatRole
import com.aistudio.birthdayautopilot.domain.GeminiChatModel
import com.aistudio.birthdayautopilot.domain.Person
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val selectedPersona: ChatPersona = ChatPersonas.CONCIERGE,
    val selectedModel: GeminiChatModel = GeminiChatModel.HELIUM,
    val customSystemInstruction: String = ChatPersonas.CONCIERGE.systemInstruction,
    val selectedPersonId: String = "",
    val isSending: Boolean = false,
    val errorMessage: String? = null,
)

class ChatViewModel(
    private val chatService: GeminiChatService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var chatJob: Job? = null

    fun selectPersona(persona: ChatPersona) {
        _uiState.update {
            it.copy(
                selectedPersona = persona,
                selectedModel = persona.recommendedModel,
                customSystemInstruction = persona.systemInstruction,
                errorMessage = null,
            )
        }
    }

    fun selectModel(model: GeminiChatModel) {
        _uiState.update { it.copy(selectedModel = model, errorMessage = null) }
    }

    fun updateSystemInstruction(instruction: String) {
        _uiState.update { it.copy(customSystemInstruction = instruction) }
    }

    fun selectContextPerson(personId: String) {
        _uiState.update { it.copy(selectedPersonId = personId) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearConversation() {
        cancelGeneration()
        _uiState.update { it.copy(messages = emptyList(), errorMessage = null) }
    }

    fun cancelGeneration() {
        chatJob?.cancel()
        chatJob = null
        _uiState.update { state ->
            state.copy(
                isSending = false,
                messages = state.messages.filterNot { it.isStreaming && it.text.isBlank() }
                    .map { if (it.isStreaming) it.copy(isStreaming = false) else it },
            )
        }
    }

    fun sendMessage(
        rawText: String,
        contextPerson: Person? = null,
        cycleYear: Int? = null,
    ) {
        val text = rawText.trim()
        val snapshot = _uiState.value
        if (text.isEmpty() || snapshot.isSending) return

        val priorHistory = snapshot.messages
        val userMessage = ChatMessage(role = ChatRole.USER, text = text)
        val placeholderId = "stream_${System.nanoTime()}"
        val placeholder = ChatMessage(
            id = placeholderId,
            role = ChatRole.MODEL,
            text = "",
            modelLabel = snapshot.selectedModel.label,
            isStreaming = true,
        )

        val personContext = AiPromptHelpers.buildPersonChatContext(contextPerson, cycleYear)
        val effectiveInstruction = buildString {
            append(snapshot.customSystemInstruction.trim())
            if (!personContext.isNullOrBlank()) {
                append("\n\n")
                append(personContext)
            }
        }.trim()

        _uiState.update {
            it.copy(
                messages = it.messages + userMessage + placeholder,
                isSending = true,
                errorMessage = null,
            )
        }

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            try {
                val res = chatService.sendMessageStreaming(
                    history = priorHistory,
                    userMessage = text,
                    selectedModel = snapshot.selectedModel,
                    systemInstruction = effectiveInstruction,
                    onPartialText = { partial, activeModel ->
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map { msg ->
                                    if (msg.id == placeholderId) {
                                        msg.copy(
                                            text = partial,
                                            modelLabel = activeModel.label,
                                            isStreaming = true,
                                        )
                                    } else {
                                        msg
                                    }
                                },
                            )
                        }
                    },
                )
                res.onSuccess { reply ->
                    val label = if (reply.usedFallback) {
                        "${reply.modelUsed.label} (fallback)"
                    } else {
                        reply.modelUsed.label
                    }
                    _uiState.update { state ->
                        state.copy(
                            isSending = false,
                            messages = state.messages.map { msg ->
                                if (msg.id == placeholderId) {
                                    msg.copy(
                                        text = reply.text,
                                        modelLabel = label,
                                        isStreaming = false,
                                        isError = false,
                                    )
                                } else {
                                    msg
                                }
                            },
                        )
                    }
                }.onFailure { err ->
                    val message = err.localizedMessage ?: "Failed to get a response."
                    _uiState.update { state ->
                        state.copy(
                            isSending = false,
                            errorMessage = message,
                            messages = state.messages.map { msg ->
                                if (msg.id == placeholderId) {
                                    msg.copy(
                                        text = message,
                                        isStreaming = false,
                                        isError = true,
                                    )
                                } else {
                                    msg
                                }
                            },
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { state ->
                    state.copy(
                        isSending = false,
                        messages = state.messages.filterNot { it.id == placeholderId && it.text.isBlank() }
                            .map { if (it.id == placeholderId) it.copy(isStreaming = false) else it },
                    )
                }
                throw e
            }
        }
    }
}
