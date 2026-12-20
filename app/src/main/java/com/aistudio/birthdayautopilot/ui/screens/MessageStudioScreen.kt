package com.aistudio.birthdayautopilot.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Expand
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.BirthdayStatus
import com.aistudio.birthdayautopilot.domain.DeliveryChannel
import com.aistudio.birthdayautopilot.domain.DeliveryHandoff
import com.aistudio.birthdayautopilot.domain.DeliveryOutcome
import com.aistudio.birthdayautopilot.domain.DraftStatus
import com.aistudio.birthdayautopilot.domain.MessageDraft
import com.aistudio.birthdayautopilot.domain.MessageLength
import com.aistudio.birthdayautopilot.domain.MessageTone
import com.aistudio.birthdayautopilot.domain.ProviderType
import com.aistudio.birthdayautopilot.domain.WhatsAppHandoffBuilder
import com.aistudio.birthdayautopilot.ui.components.AppCard
import com.aistudio.birthdayautopilot.ui.components.PersonAvatar
import com.aistudio.birthdayautopilot.ui.components.StatusPill
import com.aistudio.birthdayautopilot.ui.theme.AppTone
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.AiUiState
import com.aistudio.birthdayautopilot.ui.viewmodel.BirthdayViewModel
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MessageStudioScreen(
    birthdayId: String,
    personId: String,
    state: MainUiState.Ready,
    viewModel: BirthdayViewModel,
    onEditPerson: (personId: String) -> Unit,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onShowMessage: (String) -> Unit,
    onCreateSong: (personId: String) -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val palette = MaterialTheme.appColors
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()

    val person = remember(state.people, personId) {
        state.people.firstOrNull { it.id == personId }
    }
    val nextOccurrence = remember(person, state.settings.userTimezone) {
        person?.let { BirthdayEngine.nextOccurrence(it, state.settings.userTimezone) }
    }
    val resolvedBirthdayId = remember(birthdayId, person, nextOccurrence) {
        when {
            birthdayId.isNotBlank() -> birthdayId
            person != null && nextOccurrence != null -> BirthdayEngine.birthdayIdFor(person.id, nextOccurrence.first.year)
            else -> ""
        }
    }
    val birthday = remember(state.birthdays, resolvedBirthdayId) {
        state.birthdays.firstOrNull { it.id == resolvedBirthdayId }
    }
    val savedDraft = remember(state.drafts, resolvedBirthdayId) {
        state.drafts.firstOrNull { it.birthdayId == resolvedBirthdayId }
    }
    val latestHandoff = remember(state.handoffs, resolvedBirthdayId) {
        state.handoffs.filter { it.birthdayId == resolvedBirthdayId }.maxByOrNull { it.atMillis }
    }

    if (person == null || resolvedBirthdayId.isBlank()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Message Studio") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Birthday not found.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text("Go back") }
            }
        }
        return
    }

    val cycleYear = birthday?.cycleYear ?: nextOccurrence?.first?.year ?: java.time.LocalDate.now().year
    val dateIso = birthday?.dateIso?.ifBlank { nextOccurrence?.first?.toString() ?: "" }
        ?: nextOccurrence?.first?.toString()
        ?: java.time.LocalDate.now().toString()
    val ageTurning = BirthdayEngine.ageTurning(person.birthYear, cycleYear)

    var messageBody by remember(resolvedBirthdayId) { mutableStateOf(savedDraft?.body ?: "") }
    var selectedTone by remember(resolvedBirthdayId) { mutableStateOf(savedDraft?.tone ?: person.preferredTone) }
    var selectedLength by remember(resolvedBirthdayId) { mutableStateOf(savedDraft?.length ?: MessageLength.STANDARD) }
    var customInstruction by remember { mutableStateOf("") }
    var providerType by remember(resolvedBirthdayId) { mutableStateOf(savedDraft?.providerType ?: ProviderType.MANUAL) }
    var localRevision by remember(resolvedBirthdayId) { mutableIntStateOf(savedDraft?.revision ?: 0) }
    var isSaving by remember { mutableStateOf(false) }
    var savedOnce by remember { mutableStateOf(savedDraft != null) }
    var hasDirtyEdit by remember { mutableStateOf(false) }

    var pendingConfirmChannel by remember { mutableStateOf<DeliveryChannel?>(null) }
    var pendingConfirmHandoff by remember { mutableStateOf<DeliveryHandoff?>(null) }
    var showTranslateDialog by remember { mutableStateOf(false) }
    var showVariationsSheet by remember { mutableStateOf(false) }

    // Keep revision synced if Firestore updates externally when no dirty edit is active
    LaunchedEffect(savedDraft?.revision) {
        if (savedDraft != null && !hasDirtyEdit && savedDraft.revision > localRevision) {
            localRevision = savedDraft.revision
            if (messageBody.isBlank()) messageBody = savedDraft.body
        }
    }

    // Clear AI transient banner when leaving
    DisposableEffect(Unit) {
        onDispose { viewModel.resetAiState() }
    }

    suspend fun persistCurrentDraft(status: DraftStatus = DraftStatus.DRAFT): MessageDraft? {
        isSaving = true
        val res = viewModel.saveDraft(
            birthdayId = resolvedBirthdayId,
            personId = person.id,
            cycleYear = cycleYear,
            dateIso = dateIso,
            body = messageBody,
            tone = selectedTone,
            length = selectedLength,
            status = status,
            providerType = providerType,
            currentRevision = localRevision,
        )
        isSaving = false
        return res.getOrNull()?.also {
            localRevision = it.revision
            savedOnce = true
            hasDirtyEdit = false
        }
    }

    // Debounced autosave
    LaunchedEffect(messageBody, selectedTone, selectedLength, hasDirtyEdit) {
        if (!hasDirtyEdit || messageBody.isBlank()) return@LaunchedEffect
        delay(900L)
        persistCurrentDraft()
    }

    val isAiBusy = aiState is AiUiState.Loading || aiState is AiUiState.Streaming
    val isCompleted = birthday?.status == BirthdayStatus.COMPLETED
    val isHandedOff = birthday?.status == BirthdayStatus.HANDED_OFF
    val hasUsablePhone = WhatsAppHandoffBuilder.sanitizePhoneNumber(person.phoneNumber) != null

    val handleBack = {
        scope.launch {
            if (hasDirtyEdit && messageBody.isNotBlank()) persistCurrentDraft()
            onBack()
        }
        Unit
    }
    BackHandler(onBack = handleBack)

    suspend fun launchChannelHandoff(channel: DeliveryChannel) {
        if (messageBody.isBlank()) {
            onShowMessage("Write or generate a message first.")
            return
        }
        val persisted = persistCurrentDraft(DraftStatus.READY) ?: run {
            onShowMessage("Could not save draft before handoff.")
            return
        }
        val outcome = when (channel) {
            DeliveryChannel.WHATSAPP -> {
                val url = WhatsAppHandoffBuilder.buildWhatsAppUrl(person.phoneNumber, messageBody)
                if (url == null) {
                    onShowMessage("Add a valid phone number with country code for WhatsApp.")
                    return
                }
                if (tryStartIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))) {
                    DeliveryOutcome.LAUNCHED
                } else {
                    DeliveryOutcome.LAUNCH_FAILED
                }
            }
            DeliveryChannel.SMS -> {
                val digits = WhatsAppHandoffBuilder.sanitizePhoneNumber(person.phoneNumber) ?: ""
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
                    putExtra("sms_body", messageBody.trim())
                }
                if (tryStartIntent(context, intent)) DeliveryOutcome.LAUNCHED else DeliveryOutcome.LAUNCH_FAILED
            }
            DeliveryChannel.SHARE -> {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, messageBody.trim())
                }
                if (tryStartIntent(context, Intent.createChooser(intent, "Send birthday wish"))) {
                    DeliveryOutcome.LAUNCHED
                } else {
                    DeliveryOutcome.LAUNCH_FAILED
                }
            }
            DeliveryChannel.CLIPBOARD -> {
                clipboard.setText(AnnotatedString(messageBody.trim()))
                onShowMessage("Copied to clipboard.")
                DeliveryOutcome.COPIED
            }
            DeliveryChannel.INSTAGRAM, DeliveryChannel.SNAPCHAT, DeliveryChannel.LINKEDIN -> {
                clipboard.setText(AnnotatedString(messageBody.trim()))
                val pkg = when (channel) {
                    DeliveryChannel.INSTAGRAM -> "com.instagram.android"
                    DeliveryChannel.SNAPCHAT -> "com.snapchat.android"
                    DeliveryChannel.LINKEDIN -> "com.linkedin.android"
                }
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                val started = if (launch != null) {
                    tryStartIntent(context, launch)
                } else {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, messageBody.trim())
                    }
                    tryStartIntent(context, Intent.createChooser(share, "Open ${channel.displayName}"))
                }
                onShowMessage("Message copied — paste it in ${channel.displayName}.")
                if (started) DeliveryOutcome.LAUNCHED else DeliveryOutcome.COPIED
            }
        }

        val handoffId = viewModel.recordHandoff(
            birthdayId = resolvedBirthdayId,
            personId = person.id,
            cycleYear = cycleYear,
            dateIso = dateIso,
            draft = persisted,
            channel = channel,
            outcome = outcome,
        ).getOrNull()

        if (outcome == DeliveryOutcome.LAUNCHED || outcome == DeliveryOutcome.COPIED) {
            pendingConfirmHandoff = handoffId?.let {
                DeliveryHandoff(
                    id = it,
                    birthdayId = resolvedBirthdayId,
                    draftId = persisted.id,
                    draftRevision = persisted.revision,
                    bodyHash = WhatsAppHandoffBuilder.bodyHashSha256(persisted.body),
                    channel = channel,
                    outcome = outcome,
                    atMillis = System.currentTimeMillis(),
                )
            }
            pendingConfirmChannel = channel
        } else {
            onShowMessage("Could not open ${channel.displayName}. Message stays saved as a draft.")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Message for ${person.name}") },
                navigationIcon = {
                    IconButton(onClick = handleBack, modifier = Modifier.testTag("studio_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (messageBody.isNotBlank()) {
                                clipboard.setText(AnnotatedString(messageBody.trim()))
                                onShowMessage("Copied to clipboard.")
                            }
                        },
                        modifier = Modifier.testTag("studio_copy_icon"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy message")
                    }
                },
            )
        },
        containerColor = palette.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Recipient context card
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PersonAvatar(name = person.name, highlight = isCompleted)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(person.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                val phoneLabel = person.phoneNumber?.takeIf { it.isNotBlank() } ?: "No phone"
                                val ageLabel = ageTurning?.let { " · Turns $it" } ?: ""
                                Text(
                                    "${person.relationship.displayName}$ageLabel · $phoneLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                            }
                            if (isCompleted) {
                                StatusPill("Sent", AppTone.SUCCESS, icon = Icons.Outlined.CheckCircle)
                            } else if (isHandedOff) {
                                StatusPill("Confirm?", AppTone.WARNING)
                            }
                        }
                        if (!hasUsablePhone) {
                            Text(
                                "Add a phone number with country code (e.g. +1 555 123 4567) for WhatsApp or SMS handoff.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.warning,
                            )
                        }
                        if (person.importantFacts.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Known facts", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(
                                person.importantFacts.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }

                // Tone & length controls
                AppCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Tone", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MessageTone.entries.forEach { t ->
                                FilterChip(
                                    selected = selectedTone == t,
                                    onClick = {
                                        selectedTone = t
                                        hasDirtyEdit = true
                                    },
                                    label = { Text(t.displayName) },
                                )
                            }
                        }
                        Text("Length", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MessageLength.entries.forEach { l ->
                                FilterChip(
                                    selected = selectedLength == l,
                                    onClick = {
                                        selectedLength = l
                                        hasDirtyEdit = true
                                    },
                                    label = { Text(l.displayName) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = customInstruction,
                            onValueChange = { customInstruction = it.take(200) },
                            placeholder = { Text("Optional tweak (e.g. mention weekend coffee)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("studio_custom_instruction"),
                        )
                    }
                }

                // AI Error Banner
                if (aiState is AiUiState.Error) {
                    val err = (aiState as AiUiState.Error).message
                    Surface(
                        color = palette.dangerContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = palette.onDangerContainer)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(err, style = MaterialTheme.typography.bodySmall, color = palette.onDangerContainer)
                                TextButton(onClick = { viewModel.resetAiState() }) {
                                    Text("Dismiss", color = palette.onDangerContainer)
                                }
                            }
                        }
                    }
                }

                // Message Editor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Your message", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = when {
                            isSaving -> "Saving…"
                            savedOnce && !hasDirtyEdit -> "Saved · ${messageBody.length} chars"
                            else -> "${messageBody.length} chars"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (savedOnce && !hasDirtyEdit && !isSaving) palette.success else palette.textSecondary,
                    )
                }
                OutlinedTextField(
                    value = messageBody,
                    onValueChange = {
                        messageBody = it.take(5000)
                        providerType = ProviderType.MANUAL
                        hasDirtyEdit = true
                    },
                    placeholder = { Text("Write a birthday greeting or tap Generate with AI…") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth().testTag("studio_message_input"),
                )

                // AI quick rewrite chips
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {
                            if (!isAiBusy) {
                                viewModel.rewriteDraftWithAi(person, messageBody, selectedTone, MessageLength.SHORT) { text ->
                                    messageBody = text
                                    providerType = ProviderType.FIREBASE_AI_LOGIC
                                    hasDirtyEdit = true
                                }
                            }
                        },
                        label = { Text("Shorten") },
                        leadingIcon = { Icon(Icons.Outlined.Compress, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    AssistChip(
                        onClick = {
                            if (!isAiBusy) {
                                viewModel.rewriteDraftWithAi(person, messageBody, selectedTone, MessageLength.EXPANDED) { text ->
                                    messageBody = text
                                    providerType = ProviderType.FIREBASE_AI_LOGIC
                                    hasDirtyEdit = true
                                }
                            }
                        },
                        label = { Text("Expand") },
                        leadingIcon = { Icon(Icons.Outlined.Expand, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    AssistChip(
                        onClick = { if (!isAiBusy) showTranslateDialog = true },
                        label = { Text("Translate") },
                        leadingIcon = { Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    AssistChip(
                        onClick = {
                            if (!isAiBusy) {
                                showVariationsSheet = true
                                viewModel.generateThreeVariations(person, selectedLength, ageTurning)
                            }
                        },
                        label = { Text("3 Variations") },
                        leadingIcon = { Icon(Icons.Outlined.Casino, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }

                // Generate / Stop button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            viewModel.generateDraftWithAi(
                                person = person,
                                tone = selectedTone,
                                length = selectedLength,
                                ageTurning = ageTurning,
                                customInstruction = customInstruction,
                            ) { text ->
                                messageBody = text
                                providerType = ProviderType.FIREBASE_AI_LOGIC
                                hasDirtyEdit = true
                            }
                        },
                        enabled = !isAiBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("studio_generate_ai_button"),
                    ) {
                        if (isAiBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.size(8.dp))
                            Text(if (aiState is AiUiState.Streaming) "Writing…" else "Drafting with Gemini…")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Generate with AI")
                        }
                    }
                    if (isAiBusy) {
                        OutlinedButton(
                            onClick = { viewModel.cancelAiGeneration() },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("studio_cancel_ai_button"),
                        ) {
                            Text("Stop")
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onCreateSong(person.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("studio_create_song_button"),
                ) {
                    Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Compose birthday song with Lyria")
                }

                // Primary delivery action
                when {
                    isCompleted -> Button(
                        onClick = onOpenHistory,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Marked as sent · View Activity")
                    }
                    isHandedOff -> Button(
                        onClick = {
                            pendingConfirmHandoff = latestHandoff
                            pendingConfirmChannel = latestHandoff?.channel ?: person.preferredDeliveryChannel
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("studio_confirm_sent_button"),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Did you send it? Confirm status")
                    }
                    !hasUsablePhone && (person.preferredDeliveryChannel == DeliveryChannel.WHATSAPP || person.preferredDeliveryChannel == DeliveryChannel.SMS) -> {
                        Button(
                            onClick = { onEditPerson(person.id) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Text("Add phone number to send")
                        }
                    }
                    person.preferredDeliveryChannel == DeliveryChannel.WHATSAPP -> Button(
                        onClick = { scope.launch { launchChannelHandoff(DeliveryChannel.WHATSAPP) } },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.whatsappGreen,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("studio_send_whatsapp_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Send on WhatsApp")
                    }
                    else -> Button(
                        onClick = { scope.launch { launchChannelHandoff(person.preferredDeliveryChannel) } },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("studio_send_primary_button"),
                    ) {
                        Text("Send via ${person.preferredDeliveryChannel.displayName}")
                    }
                }

                // Alternate handoff channels
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    if (hasUsablePhone && person.preferredDeliveryChannel != DeliveryChannel.SMS) {
                        OutlinedButton(onClick = { scope.launch { launchChannelHandoff(DeliveryChannel.SMS) } }) {
                            Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("SMS")
                        }
                    }
                    if (person.preferredDeliveryChannel != DeliveryChannel.SHARE) {
                        OutlinedButton(onClick = { scope.launch { launchChannelHandoff(DeliveryChannel.SHARE) } }) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Share")
                        }
                    }
                    OutlinedButton(onClick = { scope.launch { launchChannelHandoff(DeliveryChannel.CLIPBOARD) } }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Copy")
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    pendingConfirmChannel?.let { channel ->
        AlertDialog(
            onDismissRequest = { pendingConfirmChannel = null },
            title = { Text("Did you send the message?") },
            text = {
                Text(
                    "Opening ${channel.displayName} doesn't automatically confirm delivery. Mark this birthday as sent only after you actually pressed send.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmChannel = null
                        scope.launch {
                            val draft = persistCurrentDraft(DraftStatus.CONFIRMED_SENT) ?: MessageDraft(
                                id = resolvedBirthdayId,
                                birthdayId = resolvedBirthdayId,
                                personId = person.id,
                                body = messageBody,
                                tone = selectedTone,
                                length = selectedLength,
                                providerType = providerType,
                                revision = localRevision.coerceAtLeast(1),
                            )
                            viewModel.confirmSent(
                                birthdayId = resolvedBirthdayId,
                                personId = person.id,
                                cycleYear = cycleYear,
                                dateIso = dateIso,
                                draft = draft,
                                handoff = pendingConfirmHandoff ?: latestHandoff,
                                channel = channel,
                                sent = true,
                            )
                        }
                    },
                    modifier = Modifier.testTag("confirm_yes_sent_button"),
                ) {
                    Text("Yes, I sent it")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingConfirmChannel = null
                        val draft = MessageDraft(
                            id = resolvedBirthdayId,
                            birthdayId = resolvedBirthdayId,
                            personId = person.id,
                            body = messageBody,
                            tone = selectedTone,
                            length = selectedLength,
                            providerType = providerType,
                            revision = localRevision.coerceAtLeast(1),
                        )
                        viewModel.confirmSent(
                            birthdayId = resolvedBirthdayId,
                            personId = person.id,
                            cycleYear = cycleYear,
                            dateIso = dateIso,
                            draft = draft,
                            handoff = pendingConfirmHandoff ?: latestHandoff,
                            channel = channel,
                            sent = false,
                        )
                    },
                ) {
                    Text("Not yet")
                }
            },
        )
    }

    if (showTranslateDialog) {
        val languages = listOf("Spanish", "French", "Hindi", "German", "Portuguese", "Japanese")
        AlertDialog(
            onDismissRequest = { showTranslateDialog = false },
            title = { Text("Translate draft") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.forEach { lang ->
                        AssistChip(
                            onClick = {
                                showTranslateDialog = false
                                viewModel.translateDraftWithAi(messageBody, lang) { text ->
                                    messageBody = text
                                    providerType = ProviderType.FIREBASE_AI_LOGIC
                                    hasDirtyEdit = true
                                }
                            },
                            label = { Text(lang) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTranslateDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showVariationsSheet) {
        ModalBottomSheet(onDismissRequest = { showVariationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("3 tone variations", style = MaterialTheme.typography.headlineSmall)
                when (val s = aiState) {
                    is AiUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text("Crafting warm, funny, and emotional options…")
                        }
                    }
                    is AiUiState.VariationsReady -> {
                        s.options.forEach { (tone, body) ->
                            AppCard(
                                onClick = {
                                    messageBody = body
                                    selectedTone = tone
                                    providerType = ProviderType.FIREBASE_AI_LOGIC
                                    hasDirtyEdit = true
                                    showVariationsSheet = false
                                },
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StatusPill(tone.displayName, AppTone.INFO)
                                    Text(body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    is AiUiState.Error -> {
                        Text(s.message, color = palette.danger, style = MaterialTheme.typography.bodyMedium)
                    }
                    else -> Unit
                }
            }
        }
    }
}

private fun tryStartIntent(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: Exception) {
    false
}
