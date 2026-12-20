package com.aistudio.birthdayautopilot.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.ChatMessage
import com.aistudio.birthdayautopilot.domain.ChatPersona
import com.aistudio.birthdayautopilot.domain.ChatPersonas
import com.aistudio.birthdayautopilot.domain.ChatRole
import com.aistudio.birthdayautopilot.domain.GeminiChatModel
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.ChatUiState
import com.aistudio.birthdayautopilot.ui.viewmodel.ChatViewModel

private val STARTER_PROMPTS = listOf(
    "Give me 5 thoughtful gift ideas under $50",
    "Help me write a heartfelt 30th birthday toast",
    "Plan a relaxed backyard surprise dinner schedule",
    "Write 3 playful short texts I can send right now",
)

@Composable
fun ChatScreen(
    people: List<Person>,
    userTimezone: String,
    viewModel: ChatViewModel,
    onOpenMusicStudio: (personId: String) -> Unit,
    onCopiedMessage: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    ChatScreenContent(
        uiState = uiState,
        people = people,
        onSelectPersona = viewModel::selectPersona,
        onSelectModel = viewModel::selectModel,
        onSelectContextPerson = viewModel::selectContextPerson,
        onUpdateSystemInstruction = viewModel::updateSystemInstruction,
        onSendMessage = { raw ->
            val person = people.firstOrNull { it.id == uiState.selectedPersonId }
            val nextYear = person?.let { BirthdayEngine.nextOccurrence(it, userTimezone)?.first?.year }
            viewModel.sendMessage(raw, contextPerson = person, cycleYear = nextYear)
        },
        onStopGeneration = viewModel::cancelGeneration,
        onClearChat = viewModel::clearConversation,
        onOpenMusicStudio = { onOpenMusicStudio(uiState.selectedPersonId) },
        onCopyText = { text ->
            clipboard.setText(AnnotatedString(text))
            onCopiedMessage()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreenContent(
    uiState: ChatUiState,
    people: List<Person>,
    onSelectPersona: (ChatPersona) -> Unit,
    onSelectModel: (GeminiChatModel) -> Unit,
    onSelectContextPerson: (String) -> Unit,
    onUpdateSystemInstruction: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onClearChat: () -> Unit,
    onOpenMusicStudio: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    val palette = MaterialTheme.appColors
    var composerText by remember { mutableStateOf("") }
    var showSystemDialog by remember { mutableStateOf(false) }
    var showPersonMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val selectedPerson = remember(people, uiState.selectedPersonId) {
        people.firstOrNull { it.id == uiState.selectedPersonId }
    }

    val lastMessageLength = uiState.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }
    LaunchedEffect(lastMessageLength) {
        if (uiState.messages.isNotEmpty() && uiState.isSending) {
            listState.scrollToItem(uiState.messages.lastIndex)
        }
    }

    if (showSystemDialog) {
        var draftInstruction by remember(uiState.customSystemInstruction) {
            mutableStateOf(uiState.customSystemInstruction)
        }
        AlertDialog(
            onDismissRequest = { showSystemDialog = false },
            title = { Text("System instruction") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Guide the chatbot's role, tone, and rules across this conversation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    OutlinedTextField(
                        value = draftInstruction,
                        onValueChange = { draftInstruction = it },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_system_instruction_input"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateSystemInstruction(draftInstruction)
                        showSystemDialog = false
                    },
                    modifier = Modifier.testTag("chat_system_instruction_save_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSystemDialog = false }) { Text("Cancel") }
            },
        )
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(uiState.selectedPersona.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${uiState.selectedModel.label} · ${uiState.selectedModel.bestFor}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenMusicStudio,
                        modifier = Modifier.testTag("chat_open_music_button"),
                    ) {
                        Icon(Icons.Outlined.MusicNote, contentDescription = "Open Birthday Song Studio")
                    }
                    IconButton(
                        onClick = { showSystemDialog = true },
                        modifier = Modifier.testTag("chat_system_instruction_button"),
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Edit system instruction")
                    }
                    if (uiState.messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("chat_clear_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear conversation")
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = palette.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth().imePadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = composerText,
                        onValueChange = { composerText = it },
                        placeholder = { Text("Ask about gifts, speeches, plans…") },
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field"),
                    )
                    if (uiState.isSending) {
                        FilledIconButton(
                            onClick = onStopGeneration,
                            modifier = Modifier.size(48.dp).testTag("chat_stop_button"),
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = "Stop response")
                        }
                    } else {
                        FilledIconButton(
                            onClick = {
                                val text = composerText
                                if (text.isNotBlank()) {
                                    composerText = ""
                                    onSendMessage(text)
                                }
                            },
                            enabled = composerText.isNotBlank(),
                            modifier = Modifier.size(48.dp).testTag("chat_send_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message")
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Persona & model selectors
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(ChatPersonas.ALL, key = { it.id }) { persona ->
                    FilterChip(
                        selected = uiState.selectedPersona.id == persona.id,
                        onClick = { onSelectPersona(persona) },
                        label = { Text(persona.shortLabel) },
                        modifier = Modifier.testTag("chat_persona_${persona.id}"),
                    )
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(GeminiChatModel.entries, key = { it.modelId }) { model ->
                    AssistChip(
                        onClick = { onSelectModel(model) },
                        label = {
                            Text(
                                text = model.label.removePrefix("Gemini "),
                                fontWeight = if (uiState.selectedModel == model) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (uiState.selectedModel == model) palette.primary else palette.textSecondary,
                            )
                        },
                        modifier = Modifier.testTag("chat_model_${model.name.lowercase()}"),
                    )
                }
                if (people.isNotEmpty()) {
                    item {
                        AssistChip(
                            onClick = { showPersonMenu = true },
                            leadingIcon = {
                                Icon(Icons.Outlined.PersonOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(selectedPerson?.name ?: "Add person context") },
                            modifier = Modifier.testTag("chat_person_context_chip"),
                        )
                        DropdownMenu(
                            expanded = showPersonMenu,
                            onDismissRequest = { showPersonMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("No contact context") },
                                onClick = {
                                    onSelectContextPerson("")
                                    showPersonMenu = false
                                },
                            )
                            people.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} · ${p.relationship.displayName}") },
                                    onClick = {
                                        onSelectContextPerson(p.id)
                                        showPersonMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.messages.isEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("chat_empty_state"),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Spacer(Modifier.height(16.dp))
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = uiState.selectedPersona.title,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = uiState.selectedPersona.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                            )
                            Spacer(Modifier.height(16.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                STARTER_PROMPTS.forEach { prompt ->
                                    AssistChip(
                                        onClick = { onSendMessage(prompt) },
                                        label = { Text(prompt) },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_message_list"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(uiState.messages, key = { it.id }) { msg ->
                        ChatBubble(
                            message = msg,
                            onCopy = { onCopyText(msg.text) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onCopy: () -> Unit,
) {
    val palette = MaterialTheme.appColors
    val isUser = message.role == ChatRole.USER

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = when {
                message.isError -> palette.dangerContainer
                isUser -> palette.primary
                else -> palette.surface
            },
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp,
            ),
            tonalElevation = if (isUser) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!isUser && !message.modelLabel.isNullOrBlank()) {
                    Text(
                        text = message.modelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isError) palette.onDangerContainer else palette.textSecondary,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                if (message.isStreaming && message.text.isBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Thinking…", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            message.isError -> palette.onDangerContainer
                            isUser -> palette.onPrimary
                            else -> palette.textPrimary
                        },
                    )
                }
                if (!isUser && !message.isStreaming && !message.isError && message.text.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.size(48.dp).testTag("chat_copy_${message.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy reply",
                                modifier = Modifier.size(18.dp),
                                tint = palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
