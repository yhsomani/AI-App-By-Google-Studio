package com.aistudio.birthdayautopilot.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.birthdayautopilot.data.BirthdayRepository
import com.aistudio.birthdayautopilot.data.DeviceContactsReader
import com.aistudio.birthdayautopilot.data.FirebaseAiService
import com.aistudio.birthdayautopilot.data.extractRootFirestoreError
import com.aistudio.birthdayautopilot.domain.ActivityEntry
import com.aistudio.birthdayautopilot.domain.AiPromptBuilder
import com.aistudio.birthdayautopilot.domain.Birthday
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.BirthdayStatus
import com.aistudio.birthdayautopilot.domain.ContactCsvService
import com.aistudio.birthdayautopilot.domain.CsvImportCandidate
import com.aistudio.birthdayautopilot.domain.CsvImportPreview
import com.aistudio.birthdayautopilot.domain.DataExportBuilder
import com.aistudio.birthdayautopilot.domain.DeliveryChannel
import com.aistudio.birthdayautopilot.domain.DeliveryHandoff
import com.aistudio.birthdayautopilot.domain.DeliveryOutcome
import com.aistudio.birthdayautopilot.domain.DraftStatus
import com.aistudio.birthdayautopilot.domain.MessageDraft
import com.aistudio.birthdayautopilot.domain.MessageLength
import com.aistudio.birthdayautopilot.domain.MessageTone
import com.aistudio.birthdayautopilot.domain.NextBirthdayResult
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.ProviderType
import com.aistudio.birthdayautopilot.domain.UserSettings
import com.aistudio.birthdayautopilot.domain.WhatsAppHandoffBuilder
import com.aistudio.birthdayautopilot.reminders.ReminderAlarmScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant

sealed interface MainUiState {
    data object Loading : MainUiState
    data class Ready(
        val people: List<Person>,
        val birthdays: List<Birthday>,
        val drafts: List<MessageDraft>,
        val handoffs: List<DeliveryHandoff>,
        val settings: UserSettings,
        val upcoming: List<NextBirthdayResult>,
        val actionNeeded: List<NextBirthdayResult>,
        val todayCompleted: List<NextBirthdayResult>,
        val upcomingNext30: List<NextBirthdayResult>,
        val activityEntries: List<ActivityEntry>,
        val leapRepairNeeded: List<Person>,
    ) : MainUiState
    data class Error(val message: String) : MainUiState
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val partialText: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class VariationsReady(val options: List<Pair<MessageTone, String>>) : AiUiState
    data class Error(val message: String) : AiUiState
}

sealed interface UiEvent {
    data class Snackbar(val message: String, val undoPerson: Person? = null) : UiEvent
}

class BirthdayViewModel(
    private val repository: BirthdayRepository,
    private val aiService: FirebaseAiService,
    private val appContext: Context,
) : ViewModel() {

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val retryTrigger = MutableStateFlow(0)
    private var aiJob: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<MainUiState> = retryTrigger.flatMapLatest {
        combine(
            repository.observePeople(),
            repository.observeBirthdays(),
            repository.observeDrafts(),
            repository.observeDeliveryHandoffs(),
            repository.observeSettings(),
        ) { people, birthdays, drafts, handoffs, settings ->
            val activePeople = people.filter { !it.isDeleted }
            val peopleById = activePeople.associateBy { it.id }
            val birthdaysById = birthdays.associateBy { it.id }
            val draftsByBirthdayId = drafts.associateBy { it.birthdayId }
            val latestHandoffByBirthday = handoffs
                .sortedByDescending { it.atMillis }
                .groupBy { it.birthdayId }
                .mapValues { it.value.first() }

            val upcoming = BirthdayEngine.buildUpcomingList(
                people = activePeople,
                birthdaysById = birthdaysById,
                draftsByBirthdayId = draftsByBirthdayId,
                latestHandoffsByBirthdayId = latestHandoffByBirthday,
                userTimezone = settings.userTimezone,
                nowInstant = Instant.now(),
            )

            val actionNeeded = upcoming.filter { !it.isCompleted && it.daysUntil <= 7 }
            val todayCompleted = upcoming.filter { it.isToday && it.isCompleted }
            val upcomingNext30 = upcoming.filter { !it.isToday && it.daysUntil in 1..30 }
            val leapRepairNeeded = activePeople.filter { !it.hasResolvableBirthday }

            val activityEntries = drafts
                .sortedByDescending { maxOf(it.updatedAtMillis, latestHandoffByBirthday[it.birthdayId]?.atMillis ?: 0L) }
                .map { draft ->
                    ActivityEntry(
                        draft = draft,
                        person = peopleById[draft.personId],
                        birthday = birthdaysById[draft.birthdayId],
                        latestHandoff = latestHandoffByBirthday[draft.birthdayId],
                    )
                }

            MainUiState.Ready(
                people = activePeople.sortedBy { it.name.lowercase() },
                birthdays = birthdays,
                drafts = drafts,
                handoffs = handoffs,
                settings = settings,
                upcoming = upcoming,
                actionNeeded = actionNeeded,
                todayCompleted = todayCompleted,
                upcomingNext30 = upcomingNext30,
                activityEntries = activityEntries,
                leapRepairNeeded = leapRepairNeeded,
            ) as MainUiState
        }.catch { error ->
            val root = extractRootFirestoreError(error)
            if (root == null && error is CancellationException) throw error
            val msg = (root as? FirebaseFirestoreException)?.message
                ?: root?.localizedMessage
                ?: "Unable to load birthday data."
            Log.e("BirthdayViewModel", "Stream error in uiState", error)
            emit(MainUiState.Error(msg))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MainUiState.Loading,
    )

    fun retryLoad() {
        retryTrigger.value += 1
    }

    fun syncReminderSchedule(people: List<Person>, settings: UserSettings) {
        if (settings.remindersEnabled) {
            ReminderAlarmScheduler.scheduleAll(appContext, people, settings)
        } else {
            ReminderAlarmScheduler.cancelAll(appContext, clearCache = true)
        }
    }

    fun clearLocalReminders() {
        ReminderAlarmScheduler.cancelAll(appContext, clearCache = true)
    }

    fun deleteAllCloudData(
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            _isDeletingAccount.value = true
            try {
                cancelAiGeneration()
                val res = repository.deleteAllUserData()
                res.onSuccess {
                    clearLocalReminders()
                    onSuccess()
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to delete cloud data. Please try again."
                    _events.tryEmit(UiEvent.Snackbar(msg))
                    onFailure(msg)
                }
            } finally {
                _isDeletingAccount.value = false
            }
        }
    }

    fun savePerson(person: Person, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val result = if (person.id.isBlank()) {
                repository.createPerson(person).map { Unit }
            } else {
                repository.updatePerson(person)
            }
            result
                .onSuccess {
                    _events.tryEmit(
                        UiEvent.Snackbar(
                            if (person.id.isBlank()) "${person.name} added." else "${person.name} updated.",
                        ),
                    )
                    onSaved()
                }
                .onFailure {
                    _events.tryEmit(UiEvent.Snackbar(it.localizedMessage ?: "Failed to save contact."))
                }
        }
    }

    fun deletePerson(person: Person) {
        viewModelScope.launch {
            repository.softDeletePerson(person)
                .onSuccess {
                    _events.tryEmit(UiEvent.Snackbar("${person.name} removed.", undoPerson = person))
                }
                .onFailure {
                    _events.tryEmit(UiEvent.Snackbar(it.localizedMessage ?: "Failed to remove contact."))
                }
        }
    }

    fun undoDelete(person: Person) {
        viewModelScope.launch {
            repository.restorePerson(person)
                .onSuccess { _events.tryEmit(UiEvent.Snackbar("${person.name} restored.")) }
                .onFailure { _events.tryEmit(UiEvent.Snackbar("Could not restore ${person.name}.")) }
        }
    }

    fun saveSettings(settings: UserSettings, showToast: Boolean = false) {
        viewModelScope.launch {
            repository.saveSettings(settings)
                .onSuccess {
                    val state = uiState.value
                    if (state is MainUiState.Ready && settings.remindersEnabled) {
                        ReminderAlarmScheduler.scheduleAll(appContext, state.people, settings)
                    }
                    if (showToast) {
                        _events.tryEmit(UiEvent.Snackbar("Settings saved."))
                    }
                }
                .onFailure {
                    _events.tryEmit(UiEvent.Snackbar(it.localizedMessage ?: "Failed to save settings."))
                }
        }
    }

    fun sendTestNotification() {
        ReminderAlarmScheduler.postNotification(
            context = appContext,
            id = 9999,
            title = "Birthday Autopilot test reminder",
            body = "Notifications are active and ready to remind you ahead of upcoming birthdays.",
        )
        _events.tryEmit(UiEvent.Snackbar("Test notification posted."))
    }

    fun cancelAiGeneration() {
        aiJob?.cancel()
        aiJob = null
        if (_aiState.value is AiUiState.Loading || _aiState.value is AiUiState.Streaming) {
            _aiState.value = AiUiState.Idle
        }
    }

    fun resetAiState() {
        cancelAiGeneration()
        _aiState.value = AiUiState.Idle
    }

    fun generateDraftWithAi(
        person: Person,
        tone: MessageTone,
        length: MessageLength,
        ageTurning: Int?,
        customInstruction: String,
        variationHint: Int = 0,
        onStreamText: (String) -> Unit,
    ) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            val prompt = AiPromptBuilder.buildDraftPrompt(
                person = person,
                tone = tone,
                length = length,
                ageTurning = ageTurning,
                customInstruction = customInstruction,
                variationHint = variationHint,
            )
            aiService.generateStreaming(prompt) { partial ->
                _aiState.value = AiUiState.Streaming(partial)
                onStreamText(partial)
            }
                .onSuccess { final ->
                    _aiState.value = AiUiState.Success(final)
                    onStreamText(final)
                }
                .onFailure { err ->
                    _aiState.value = AiUiState.Error(
                        err.localizedMessage ?: "Could not generate message. Check connection or try again.",
                    )
                }
        }
    }

    fun rewriteDraftWithAi(
        person: Person,
        currentDraft: String,
        targetTone: MessageTone,
        targetLength: MessageLength,
        customInstruction: String = "",
        onStreamText: (String) -> Unit,
    ) {
        if (currentDraft.isBlank()) {
            _events.tryEmit(UiEvent.Snackbar("Write or generate a draft first."))
            return
        }
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            val prompt = AiPromptBuilder.buildRewritePrompt(
                person = person,
                currentDraft = currentDraft,
                targetTone = targetTone,
                targetLength = targetLength,
                customInstruction = customInstruction,
            )
            aiService.generateStreaming(prompt) { partial ->
                _aiState.value = AiUiState.Streaming(partial)
                onStreamText(partial)
            }
                .onSuccess { final ->
                    _aiState.value = AiUiState.Success(final)
                    onStreamText(final)
                }
                .onFailure { err ->
                    _aiState.value = AiUiState.Error(err.localizedMessage ?: "Rewrite failed.")
                }
        }
    }

    fun translateDraftWithAi(
        currentDraft: String,
        targetLanguage: String,
        onStreamText: (String) -> Unit,
    ) {
        if (currentDraft.isBlank()) {
            _events.tryEmit(UiEvent.Snackbar("Write or generate a draft first."))
            return
        }
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            val prompt = AiPromptBuilder.buildTranslatePrompt(currentDraft, targetLanguage)
            aiService.generateStreaming(prompt) { partial ->
                _aiState.value = AiUiState.Streaming(partial)
                onStreamText(partial)
            }
                .onSuccess { final ->
                    _aiState.value = AiUiState.Success(final)
                    onStreamText(final)
                }
                .onFailure { err ->
                    _aiState.value = AiUiState.Error(err.localizedMessage ?: "Translation failed.")
                }
        }
    }

    fun generateThreeVariations(
        person: Person,
        length: MessageLength,
        ageTurning: Int?,
    ) {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            val tones = listOf(MessageTone.WARM, MessageTone.FUNNY, MessageTone.EMOTIONAL)
            val results = mutableListOf<Pair<MessageTone, String>>()
            for ((idx, tone) in tones.withIndex()) {
                val prompt = AiPromptBuilder.buildDraftPrompt(
                    person = person,
                    tone = tone,
                    length = length,
                    ageTurning = ageTurning,
                    variationHint = idx + 1,
                )
                val res = aiService.generateUnary(prompt)
                if (res.isSuccess) {
                    results.add(tone to res.getOrThrow())
                } else {
                    _aiState.value = AiUiState.Error(
                        res.exceptionOrNull()?.localizedMessage ?: "Failed to generate variations.",
                    )
                    return@launch
                }
            }
            _aiState.value = AiUiState.VariationsReady(results)
        }
    }

    suspend fun saveDraft(
        birthdayId: String,
        personId: String,
        cycleYear: Int,
        dateIso: String,
        body: String,
        tone: MessageTone,
        length: MessageLength,
        status: DraftStatus,
        providerType: ProviderType,
        currentRevision: Int,
        variationIndex: Int = 0,
        birthdayStatusOverride: BirthdayStatus? = null,
    ): Result<MessageDraft> {
        val nextRev = currentRevision + 1
        val draftResult = repository.saveDraft(
            birthdayId = birthdayId,
            personId = personId,
            body = body,
            tone = tone,
            length = length,
            status = status,
            providerType = providerType,
            variationIndex = variationIndex,
            nextRevision = nextRev,
        )
        if (draftResult.isSuccess) {
            val targetBirthdayStatus = birthdayStatusOverride ?: when {
                status == DraftStatus.CONFIRMED_SENT -> BirthdayStatus.COMPLETED
                body.isNotBlank() -> BirthdayStatus.MESSAGE_DRAFTED
                else -> BirthdayStatus.UPCOMING
            }
            repository.upsertBirthday(
                birthdayId = birthdayId,
                personId = personId,
                cycleYear = cycleYear,
                dateIso = dateIso,
                status = targetBirthdayStatus,
                draftId = birthdayId,
            )
        }
        return draftResult
    }

    suspend fun recordHandoff(
        birthdayId: String,
        personId: String,
        cycleYear: Int,
        dateIso: String,
        draft: MessageDraft,
        channel: DeliveryChannel,
        outcome: DeliveryOutcome,
    ): Result<String> {
        val bodyHash = WhatsAppHandoffBuilder.bodyHashSha256(draft.body)
        val result = repository.recordDeliveryHandoff(
            birthdayId = birthdayId,
            draftId = draft.id.ifBlank { birthdayId },
            draftRevision = draft.revision,
            bodyHash = bodyHash,
            channel = channel,
            outcome = outcome,
        )
        if (result.isSuccess && (outcome == DeliveryOutcome.LAUNCHED || outcome == DeliveryOutcome.COPIED)) {
            repository.upsertBirthday(
                birthdayId = birthdayId,
                personId = personId,
                cycleYear = cycleYear,
                dateIso = dateIso,
                status = BirthdayStatus.HANDED_OFF,
                draftId = draft.id.ifBlank { birthdayId },
            )
        }
        return result
    }

    fun confirmSent(
        birthdayId: String,
        personId: String,
        cycleYear: Int,
        dateIso: String,
        draft: MessageDraft,
        handoff: DeliveryHandoff?,
        channel: DeliveryChannel,
        sent: Boolean,
    ) {
        viewModelScope.launch {
            val currentHash = WhatsAppHandoffBuilder.bodyHashSha256(draft.body)
            val matchingHandoff = handoff?.takeIf {
                it.draftId == draft.id.ifBlank { birthdayId } &&
                    it.draftRevision == draft.revision &&
                    it.bodyHash == currentHash &&
                    it.outcome != DeliveryOutcome.CONFIRMED
            }

            val targetOutcome = if (sent) DeliveryOutcome.CONFIRMED else DeliveryOutcome.NOT_SENT
            val handoffRes = if (matchingHandoff != null) {
                repository.updateHandoffOutcome(matchingHandoff.id, targetOutcome)
            } else {
                repository.recordDeliveryHandoff(
                    birthdayId = birthdayId,
                    draftId = draft.id.ifBlank { birthdayId },
                    draftRevision = draft.revision,
                    bodyHash = currentHash,
                    channel = channel,
                    outcome = targetOutcome,
                ).map { Unit }
            }
            if (handoffRes.isFailure) {
                _events.tryEmit(
                    UiEvent.Snackbar(
                        handoffRes.exceptionOrNull()?.localizedMessage
                            ?: "Could not update delivery confirmation.",
                    ),
                )
                return@launch
            }

            if (sent) {
                val draftRes = saveDraft(
                    birthdayId = birthdayId,
                    personId = personId,
                    cycleYear = cycleYear,
                    dateIso = dateIso,
                    body = draft.body,
                    tone = draft.tone,
                    length = draft.length,
                    status = DraftStatus.CONFIRMED_SENT,
                    providerType = draft.providerType,
                    currentRevision = draft.revision,
                    birthdayStatusOverride = BirthdayStatus.COMPLETED,
                )
                if (draftRes.isSuccess) {
                    _events.tryEmit(UiEvent.Snackbar("Marked as sent."))
                } else {
                    _events.tryEmit(
                        UiEvent.Snackbar(
                            draftRes.exceptionOrNull()?.localizedMessage
                                ?: "Failed to save sent status.",
                        ),
                    )
                }
            } else {
                val bdayRes = repository.upsertBirthday(
                    birthdayId = birthdayId,
                    personId = personId,
                    cycleYear = cycleYear,
                    dateIso = dateIso,
                    status = BirthdayStatus.MESSAGE_REVIEWED,
                    draftId = draft.id.ifBlank { birthdayId },
                )
                if (bdayRes.isSuccess) {
                    _events.tryEmit(UiEvent.Snackbar("Kept as draft — not marked sent."))
                } else {
                    _events.tryEmit(
                        UiEvent.Snackbar(
                            bdayRes.exceptionOrNull()?.localizedMessage
                                ?: "Failed to update birthday status.",
                        ),
                    )
                }
            }
        }
    }

    suspend fun loadDeviceContacts(existing: List<Person>): List<CsvImportCandidate> =
        DeviceContactsReader.readBirthdays(appContext, existing)

    fun parseCsv(raw: String, existing: List<Person>): CsvImportPreview =
        ContactCsvService.parseCsv(raw, existing)

    fun importCandidates(candidates: List<Person>) {
        viewModelScope.launch {
            var count = 0
            for (p in candidates) {
                val res = repository.createPerson(p)
                if (res.isSuccess) count++
            }
            _events.tryEmit(UiEvent.Snackbar("Imported $count contact(s)."))
        }
    }

    fun exportCsvAndShare(context: Context, people: List<Person>) {
        try {
            val csv = ContactCsvService.exportCsv(people)
            shareFile(context, "birthday_autopilot_contacts.csv", "text/csv", csv)
        } catch (e: Exception) {
            _events.tryEmit(UiEvent.Snackbar("Export failed: ${e.localizedMessage}"))
        }
    }

    fun exportJsonAndShare(context: Context, state: MainUiState.Ready) {
        try {
            val json = DataExportBuilder.buildJsonExport(
                people = state.people,
                birthdays = state.birthdays,
                drafts = state.drafts,
                handoffs = state.handoffs,
                settings = state.settings,
            )
            shareFile(context, "birthday_autopilot_export_v1.json", "application/json", json)
        } catch (e: Exception) {
            _events.tryEmit(UiEvent.Snackbar("Export failed: ${e.localizedMessage}"))
        }
    }

    private fun shareFile(context: Context, filename: String, mimeType: String, content: String) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, filename)
        file.writeText(content)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share export"))
    }
}
