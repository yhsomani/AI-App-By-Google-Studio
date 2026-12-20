package com.aistudio.birthdayautopilot.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.birthdayautopilot.data.LyriaMusicService
import com.aistudio.birthdayautopilot.data.MusicGenerationRequest
import com.aistudio.birthdayautopilot.domain.AiPromptHelpers
import com.aistudio.birthdayautopilot.domain.AudioOutputFormat
import com.aistudio.birthdayautopilot.domain.GeneratedTrackTurn
import com.aistudio.birthdayautopilot.domain.LyriaModel
import com.aistudio.birthdayautopilot.domain.Person
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

data class MusicStudioUiState(
    val selectedModel: LyriaModel = LyriaModel.LYRIA_4,
    val outputFormat: AudioOutputFormat = AudioOutputFormat.WAV,
    val style: String = "Warm acoustic pop",
    val mood: String = "Joyful & heartfelt",
    val instrumentalOnly: Boolean = false,
    val promptText: String = "",
    val selectedPersonId: String = "",
    val referenceAudioName: String? = null,
    val referenceAudioMimeType: String? = null,
    val referenceAudioBytes: ByteArray? = null,
    val referenceImageName: String? = null,
    val referenceImage: Bitmap? = null,
    val tracks: List<GeneratedTrackTurn> = emptyList(),
    val activeTrackId: String? = null,
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
) {
    val activeTrack: GeneratedTrackTurn?
        get() = tracks.firstOrNull { it.id == activeTrackId } ?: tracks.lastOrNull()

    val canEditActiveTrack: Boolean
        get() = selectedModel.supportsMultiTurnEdit &&
            activeTrack?.thoughtSignature?.isNotBlank() == true
}

class MusicStudioViewModel(
    private val musicService: LyriaMusicService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MusicStudioUiState())
    val uiState: StateFlow<MusicStudioUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null
    private var progressJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var loadedFilePath: String? = null

    fun selectModel(model: LyriaModel) {
        _uiState.update { state ->
            state.copy(
                selectedModel = model,
                outputFormat = if (model.supportsWavOutput) state.outputFormat else AudioOutputFormat.MP3,
                errorMessage = null,
            )
        }
    }

    fun selectOutputFormat(format: AudioOutputFormat) {
        _uiState.update { it.copy(outputFormat = format) }
    }

    fun updateStyle(value: String) = _uiState.update { it.copy(style = value) }
    fun updateMood(value: String) = _uiState.update { it.copy(mood = value) }
    fun toggleInstrumental(value: Boolean) = _uiState.update { it.copy(instrumentalOnly = value) }
    fun updatePrompt(value: String) = _uiState.update { it.copy(promptText = value, errorMessage = null) }
    fun selectPerson(personId: String) = _uiState.update { it.copy(selectedPersonId = personId) }
    fun clearError() = _uiState.update { it.copy(errorMessage = null) }

    fun attachReferenceAudio(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val (name, mime, bytes) = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val mimeType = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: "audio/mpeg"
                    var displayName = "Reference audio"
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            displayName = c.getString(0) ?: displayName
                        }
                    }
                    val data = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not read selected audio file.")
                    Triple(displayName, mimeType, data)
                }
                if (bytes.size.toLong() > AiPromptHelpers.MAX_INLINE_MEDIA_BYTES) {
                    _uiState.update { it.copy(errorMessage = "Audio reference must be 20 MB or smaller.") }
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        referenceAudioName = name,
                        referenceAudioMimeType = mime,
                        referenceAudioBytes = bytes,
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to attach audio file.") }
            }
        }
    }

    fun clearReferenceAudio() {
        _uiState.update {
            it.copy(referenceAudioName = null, referenceAudioMimeType = null, referenceAudioBytes = null)
        }
    }

    fun attachReferenceImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val (name, bitmap) = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    var displayName = "Reference photo"
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            displayName = c.getString(0) ?: displayName
                        }
                    }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    val maxDim = 1280
                    val sample = max(1, max(bounds.outWidth, bounds.outHeight) / maxDim)
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                        ?: throw IllegalStateException("Could not decode selected photo.")
                    displayName to decoded
                }
                _uiState.update {
                    it.copy(
                        referenceImageName = name,
                        referenceImage = bitmap,
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to attach photo.") }
            }
        }
    }

    fun clearReferenceImage() {
        _uiState.update { it.copy(referenceImageName = null, referenceImage = null) }
    }

    fun generate(person: Person?, cycleYear: Int?, asEditOfActive: Boolean = false) {
        val current = _uiState.value
        if (current.isGenerating) return

        val finalPrompt = if (asEditOfActive) {
            current.promptText.trim()
        } else {
            AiPromptHelpers.buildBirthdaySongPrompt(
                person = person,
                cycleYear = cycleYear,
                style = current.style,
                mood = current.mood,
                instrumentalOnly = current.instrumentalOnly,
                customIdea = current.promptText,
                outputFormat = current.outputFormat,
                model = current.selectedModel,
            )
        }
        if (asEditOfActive && finalPrompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Describe what to change (e.g. 'Swap drums for acoustic cajon' or 'Extend the chorus').") }
            return
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
            try {
                val res = musicService.generateMusic(
                    MusicGenerationRequest(
                        prompt = finalPrompt,
                        model = current.selectedModel,
                        outputFormat = current.outputFormat,
                        referenceAudioBytes = if (current.selectedModel.supportsAudioReference) current.referenceAudioBytes else null,
                        referenceAudioMimeType = if (current.selectedModel.supportsAudioReference) current.referenceAudioMimeType else null,
                        referenceImage = if (current.selectedModel.supportsImageInput) current.referenceImage else null,
                        previousTrack = if (asEditOfActive) current.activeTrack else null,
                    ),
                )
                res.onSuccess { track ->
                    _uiState.update { state ->
                        state.copy(
                            tracks = state.tracks + track,
                            activeTrackId = track.id,
                            isGenerating = false,
                            errorMessage = null,
                            promptText = if (asEditOfActive) "" else state.promptText,
                        )
                    }
                    prepareTrack(track)
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = err.localizedMessage ?: "Music generation failed.",
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGenerating = false) }
                throw e
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        _uiState.update { it.copy(isGenerating = false) }
    }

    fun selectTrack(track: GeneratedTrackTurn) {
        _uiState.update { it.copy(activeTrackId = track.id, errorMessage = null) }
        prepareTrack(track)
    }

    private fun prepareTrack(track: GeneratedTrackTurn) {
        stopPlayback()
        val file = File(track.filePath)
        if (!file.exists()) {
            _uiState.update { it.copy(errorMessage = "Audio file is no longer cached.") }
            return
        }
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build(),
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    progressJob?.cancel()
                    _uiState.update { it.copy(isPlaying = false, positionMs = 0) }
                }
                prepare()
            }
            mediaPlayer = player
            loadedFilePath = file.absolutePath
            _uiState.update { it.copy(durationMs = player.duration.coerceAtLeast(0), positionMs = 0, isPlaying = false) }
        } catch (e: Exception) {
            _uiState.update { it.copy(errorMessage = "Could not load audio preview: ${e.localizedMessage ?: "unknown error"}") }
        }
    }

    fun togglePlayPause() {
        val track = _uiState.value.activeTrack ?: return
        if (mediaPlayer == null || loadedFilePath != track.filePath) {
            prepareTrack(track)
        }
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            progressJob?.cancel()
            _uiState.update { it.copy(isPlaying = false, positionMs = player.currentPosition) }
        } else {
            player.start()
            _uiState.update { it.copy(isPlaying = true) }
            startProgressTicker()
        }
    }

    fun seekTo(positionMs: Int) {
        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0, _uiState.value.durationMs.coerceAtLeast(0))
        player.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                val player = mediaPlayer
                if (player == null || !player.isPlaying) break
                _uiState.update { it.copy(positionMs = player.currentPosition) }
                delay(250L)
            }
        }
    }

    private fun stopPlayback() {
        progressJob?.cancel()
        progressJob = null
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        loadedFilePath = null
        _uiState.update { it.copy(isPlaying = false, positionMs = 0, durationMs = 0) }
    }

    fun shareTrack(context: Context, track: GeneratedTrackTurn) {
        val file = File(track.filePath)
        if (!file.exists()) {
            _uiState.update { it.copy(errorMessage = "Audio file is no longer available to share.") }
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = track.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Birthday Song")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share birthday song"))
    }

    override fun onCleared() {
        stopPlayback()
        generationJob?.cancel()
        super.onCleared()
    }
}
