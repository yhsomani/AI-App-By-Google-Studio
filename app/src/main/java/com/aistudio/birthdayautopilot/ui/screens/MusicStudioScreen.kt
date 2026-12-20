package com.aistudio.birthdayautopilot.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.birthdayautopilot.domain.AudioOutputFormat
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.GeneratedTrackTurn
import com.aistudio.birthdayautopilot.domain.LyriaModel
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.ui.components.AppCard
import com.aistudio.birthdayautopilot.ui.components.SectionHeader
import com.aistudio.birthdayautopilot.ui.components.StatusPill
import com.aistudio.birthdayautopilot.ui.theme.AppTone
import com.aistudio.birthdayautopilot.ui.theme.appColors
import com.aistudio.birthdayautopilot.ui.viewmodel.MusicStudioUiState
import com.aistudio.birthdayautopilot.ui.viewmodel.MusicStudioViewModel
import java.util.Locale

private val MUSIC_STYLES = listOf(
    "Warm acoustic pop",
    "Upbeat indie",
    "Lo-fi chill",
    "Classic jazz",
    "Cinematic orchestral",
    "Electronic dance",
)

private val MUSIC_MOODS = listOf(
    "Joyful & heartfelt",
    "Celebratory & energetic",
    "Nostalgic & tender",
    "Playful & funny",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MusicStudioScreen(
    initialPersonId: String,
    people: List<Person>,
    userTimezone: String,
    viewModel: MusicStudioViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialPersonId) {
        if (initialPersonId.isNotBlank() && uiState.selectedPersonId.isBlank()) {
            viewModel.selectPerson(initialPersonId)
        }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.attachReferenceAudio(context, uri)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.attachReferenceImage(context, uri)
        }
    }

    BackHandler(onBack = onBack)

    MusicStudioContent(
        uiState = uiState,
        people = people,
        userTimezone = userTimezone,
        onBack = onBack,
        onSelectModel = viewModel::selectModel,
        onSelectFormat = viewModel::selectOutputFormat,
        onSelectPerson = viewModel::selectPerson,
        onUpdateStyle = viewModel::updateStyle,
        onUpdateMood = viewModel::updateMood,
        onToggleInstrumental = viewModel::toggleInstrumental,
        onUpdatePrompt = viewModel::updatePrompt,
        onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
        onClearAudio = viewModel::clearReferenceAudio,
        onPickImage = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onClearImage = viewModel::clearReferenceImage,
        onGenerate = { asEdit ->
            val person = people.firstOrNull { it.id == uiState.selectedPersonId }
            val nextYear = person?.let { BirthdayEngine.nextOccurrence(it, userTimezone)?.first?.year }
            viewModel.generate(person = person, cycleYear = nextYear, asEditOfActive = asEdit)
        },
        onCancel = viewModel::cancelGeneration,
        onClearError = viewModel::clearError,
        onSelectTrack = viewModel::selectTrack,
        onTogglePlayPause = viewModel::togglePlayPause,
        onSeekTo = viewModel::seekTo,
        onShareTrack = { viewModel.shareTrack(context, it) },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MusicStudioContent(
    uiState: MusicStudioUiState,
    people: List<Person>,
    userTimezone: String,
    onBack: () -> Unit,
    onSelectModel: (LyriaModel) -> Unit,
    onSelectFormat: (AudioOutputFormat) -> Unit,
    onSelectPerson: (String) -> Unit,
    onUpdateStyle: (String) -> Unit,
    onUpdateMood: (String) -> Unit,
    onToggleInstrumental: (Boolean) -> Unit,
    onUpdatePrompt: (String) -> Unit,
    onPickAudio: () -> Unit,
    onClearAudio: () -> Unit,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit,
    onGenerate: (asEdit: Boolean) -> Unit,
    onCancel: () -> Unit,
    onClearError: () -> Unit,
    onSelectTrack: (GeneratedTrackTurn) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onShareTrack: (GeneratedTrackTurn) -> Unit,
) {
    val palette = MaterialTheme.appColors
    val selectedPerson = remember(people, uiState.selectedPersonId) {
        people.firstOrNull { it.id == uiState.selectedPersonId }
    }
    var personMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Birthday Song Studio")
                        Text(
                            text = "${uiState.selectedModel.label} · ${uiState.selectedModel.badge}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("music_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .testTag("music_studio_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    AppCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = palette.primary)
                                Text("Lyria model", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LyriaModel.entries.forEach { model ->
                                    FilterChip(
                                        selected = uiState.selectedModel == model,
                                        onClick = { onSelectModel(model) },
                                        label = { Text(model.label) },
                                        modifier = Modifier.testTag("music_model_${model.name.lowercase()}"),
                                    )
                                }
                            }
                            Text(
                                text = uiState.selectedModel.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )

                            if (uiState.selectedModel.supportsWavOutput) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Output:", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                    AudioOutputFormat.entries.forEach { format ->
                                        FilterChip(
                                            selected = uiState.outputFormat == format,
                                            onClick = { onSelectFormat(format) },
                                            label = { Text(format.label) },
                                            modifier = Modifier.testTag("music_format_${format.name.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (people.isNotEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        ExposedDropdownMenuBox(
                            expanded = personMenuExpanded,
                            onExpandedChange = { personMenuExpanded = !personMenuExpanded },
                        ) {
                            val label = selectedPerson?.let { p ->
                                val nextAge = BirthdayEngine.nextOccurrence(p, userTimezone)
                                    ?.first?.year?.let { BirthdayEngine.ageTurning(p.birthYear, it) }
                                if (nextAge != null) "${p.name} (turns $nextAge)" else p.name
                            } ?: "No specific person"
                            OutlinedTextField(
                                value = label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Dedicated to (optional)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = personMenuExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            )
                            ExposedDropdownMenu(
                                expanded = personMenuExpanded,
                                onDismissRequest = { personMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("No specific person") },
                                    onClick = {
                                        onSelectPerson("")
                                        personMenuExpanded = false
                                    },
                                )
                                people.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text("${p.name} · ${p.relationship.displayName}") },
                                        onClick = {
                                            onSelectPerson(p.id)
                                            personMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                    AppCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Style & mood", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                MUSIC_STYLES.forEach { s ->
                                    FilterChip(
                                        selected = uiState.style == s,
                                        onClick = { onUpdateStyle(s) },
                                        label = { Text(s) },
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                MUSIC_MOODS.forEach { m ->
                                    FilterChip(
                                        selected = uiState.mood == m,
                                        onClick = { onUpdateMood(m) },
                                        label = { Text(m) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Instrumental only", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Skip lyrics for background music or loops.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                }
                                Switch(
                                    checked = uiState.instrumentalOnly,
                                    onCheckedChange = onToggleInstrumental,
                                    modifier = Modifier.testTag("music_instrumental_switch"),
                                )
                            }

                            if (uiState.selectedModel.supportsAudioReference) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onPickAudio,
                                        modifier = Modifier.testTag("music_attach_audio_button"),
                                    ) {
                                        Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text(uiState.referenceAudioName ?: "Attach audio ref")
                                    }
                                    if (uiState.referenceAudioName != null) {
                                        IconButton(onClick = onClearAudio) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Remove audio reference")
                                        }
                                    }
                                }
                            }

                            if (uiState.selectedModel.supportsImageInput) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onPickImage,
                                        modifier = Modifier.testTag("music_attach_image_button"),
                                    ) {
                                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text(if (uiState.referenceImage != null) "Change photo" else "Pick photo for vibe")
                                    }
                                    if (uiState.referenceImage != null) {
                                        Image(
                                            bitmap = uiState.referenceImage.asImageBitmap(),
                                            contentDescription = "Selected photo inspiration",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                        IconButton(onClick = onClearImage) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Remove photo")
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = uiState.promptText,
                                onValueChange = onUpdatePrompt,
                                label = {
                                    Text(
                                        if (uiState.canEditActiveTrack) {
                                            "Song prompt or edit instruction"
                                        } else {
                                            "Custom lyrics, memories, or direction"
                                        },
                                    )
                                },
                                placeholder = {
                                    Text(
                                        if (uiState.canEditActiveTrack) {
                                            "e.g. 'Swap drums for soft brushed jazz' or 'Extend the chorus'"
                                        } else {
                                            "e.g. Mention coffee runs, hiking in Yosemite, or a sunny chorus"
                                        },
                                    )
                                },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("music_prompt_input"),
                            )
                        }
                    }
                }
            }

            if (uiState.errorMessage != null) {
                item {
                    Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        Surface(
                            color = palette.dangerContainer,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth().testTag("music_error_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = palette.onDangerContainer)
                                Text(
                                    text = uiState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onDangerContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onClearError) {
                                    Text("Dismiss", color = palette.onDangerContainer)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onGenerate(false) },
                            enabled = !uiState.isGenerating,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("music_generate_button"),
                        ) {
                            if (uiState.isGenerating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(8.dp))
                                Text("Composing with ${uiState.selectedModel.label}…")
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    if (uiState.selectedModel == LyriaModel.LYRIA_3_CLIP) {
                                        "Generate 30s clip"
                                    } else {
                                        "Generate song"
                                    },
                                )
                            }
                        }
                        if (uiState.isGenerating) {
                            OutlinedButton(
                                onClick = onCancel,
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("music_cancel_button"),
                            ) {
                                Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Stop")
                            }
                        }
                    }

                    if (uiState.canEditActiveTrack && !uiState.isGenerating) {
                        FilledTonalButton(
                            onClick = { onGenerate(true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("music_edit_turn_button"),
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Edit current song / stems (multi-turn)")
                        }
                    }
                }
            }

            uiState.activeTrack?.let { active ->
                item {
                    Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        SectionHeader(title = "Preview & export")
                        AppCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = palette.primary)
                                        Text(
                                            text = if (active.isEditTurn) "Edited version" else "Generated track",
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    StatusPill(
                                        label = active.mimeType.substringAfter('/').uppercase(Locale.US),
                                        tone = AppTone.INFO,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = onTogglePlayPause,
                                        modifier = Modifier.height(48.dp).testTag("music_play_pause_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        val duration = uiState.durationMs.coerceAtLeast(1)
                                        Slider(
                                            value = uiState.positionMs.toFloat().coerceIn(0f, duration.toFloat()),
                                            onValueChange = { onSeekTo(it.toInt()) },
                                            valueRange = 0f..duration.toFloat(),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(formatMillis(uiState.positionMs), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                            Text(formatMillis(uiState.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        }
                                    }
                                    IconButton(
                                        onClick = { onShareTrack(active) },
                                        modifier = Modifier.testTag("music_share_button"),
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Share audio")
                                    }
                                }

                                if (active.thoughtSignature != null) {
                                    Text(
                                        "Multi-turn edit signature saved · Describe stem or lyric edits above to iterate.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.primary,
                                    )
                                }

                                if (active.lyricsAndPlan.isNotBlank()) {
                                    Surface(
                                        color = palette.surfaceAlt,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(Modifier.padding(12.dp)) {
                                            Text("Song plan & lyrics", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                            Spacer(Modifier.height(4.dp))
                                            Text(active.lyricsAndPlan, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.tracks.size > 1) {
                item {
                    Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        SectionHeader(title = "Session versions (${uiState.tracks.size})")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.tracks.forEachIndexed { idx, track ->
                                AssistChip(
                                    onClick = { onSelectTrack(track) },
                                    label = {
                                        val suffix = if (track.isEditTurn) "Edit" else "Take"
                                        Text("v${idx + 1} · $suffix (${track.model.label})")
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private fun formatMillis(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
