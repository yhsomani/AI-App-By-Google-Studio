package com.aistudio.birthdayautopilot.data

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.aistudio.birthdayautopilot.domain.AiPromptHelpers
import com.aistudio.birthdayautopilot.domain.AudioOutputFormat
import com.aistudio.birthdayautopilot.domain.GeneratedTrackTurn
import com.aistudio.birthdayautopilot.domain.LyriaModel
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.UUID

private const val TAG = "LyriaMusicService"

data class MusicGenerationRequest(
    val prompt: String,
    val model: LyriaModel,
    val outputFormat: AudioOutputFormat = AudioOutputFormat.MP3,
    val referenceAudioBytes: ByteArray? = null,
    val referenceAudioMimeType: String? = null,
    val referenceImage: Bitmap? = null,
    val previousTrack: GeneratedTrackTurn? = null,
)

class LyriaMusicService(
    private val appContext: Context,
) {
    private val musicCacheDir: File by lazy {
        File(appContext.cacheDir, "music").apply { mkdirs() }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun generateMusic(request: MusicGenerationRequest): Result<GeneratedTrackTurn> {
        val cleanPrompt = request.prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a prompt describing the song you want."))
        }
        if (request.model == LyriaModel.LYRIA_4 && request.referenceAudioBytes != null) {
            if (request.referenceAudioBytes.size.toLong() > AiPromptHelpers.MAX_INLINE_MEDIA_BYTES) {
                return Result.failure(IllegalArgumentException("Reference audio must be 20 MB or smaller."))
            }
        }
        if (request.model.supportsImageInput && request.referenceImage != null) {
            if (request.referenceImage.byteCount.toLong() > AiPromptHelpers.MAX_INLINE_MEDIA_BYTES) {
                return Result.failure(IllegalArgumentException("Reference image is too large. Choose a smaller photo."))
            }
        }

        val isMultiTurnEdit = request.model.supportsMultiTurnEdit &&
            request.previousTrack != null &&
            !request.previousTrack.thoughtSignature.isNullOrBlank()

        return try {
            val resultTrack = withTimeout(request.model.timeoutMillis) {
                val model = Firebase.ai.generativeModel(
                    modelName = request.model.modelId,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO, ResponseModality.TEXT)
                    },
                )

                val response = if (isMultiTurnEdit) {
                    val prev = request.previousTrack
                    val prevFile = File(prev.filePath)
                    val prevBytes = if (prevFile.exists()) {
                        withContext(Dispatchers.IO) { prevFile.readBytes() }
                    } else {
                        null
                    }
                    val modelTurn = content("model") {
                        if (prevBytes != null && prevBytes.size.toLong() <= AiPromptHelpers.MAX_INLINE_MEDIA_BYTES) {
                            part(
                                InlineDataPart.createWithThinking(
                                    prevBytes,
                                    prev.mimeType,
                                    prevFile.name,
                                    false,
                                    prev.thoughtSignature,
                                ),
                            )
                        } else if (prev.lyricsAndPlan.isNotBlank()) {
                            part(
                                TextPart.createWithThinking(
                                    prev.lyricsAndPlan,
                                    false,
                                    prev.thoughtSignature,
                                ),
                            )
                        }
                    }
                    val userTurn = content("user") {
                        text(cleanPrompt)
                        if (request.referenceAudioBytes != null && !request.referenceAudioMimeType.isNullOrBlank()) {
                            inlineData(request.referenceAudioBytes, request.referenceAudioMimeType)
                        }
                    }
                    model.generateContent(
                        content("user") { text(prev.prompt) },
                        modelTurn,
                        userTurn,
                    )
                } else {
                    val input = content("user") {
                        text(
                            if (request.model == LyriaModel.LYRIA_4 && request.outputFormat == AudioOutputFormat.WAV && "wav" !in cleanPrompt.lowercase()) {
                                "$cleanPrompt\n\nOutput format: 48 kHz WAV (audio/wav)."
                            } else {
                                cleanPrompt
                            },
                        )
                        if (request.model.supportsAudioReference &&
                            request.referenceAudioBytes != null &&
                            !request.referenceAudioMimeType.isNullOrBlank()
                        ) {
                            inlineData(request.referenceAudioBytes, request.referenceAudioMimeType)
                        }
                        if (request.model.supportsImageInput && request.referenceImage != null) {
                            image(request.referenceImage)
                        }
                    }
                    model.generateContent(input)
                }

                val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
                val audioPart = parts.filterIsInstance<InlineDataPart>()
                    .firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) || it.inlineData.isNotEmpty() }
                if (audioPart == null || audioPart.inlineData.isEmpty()) {
                    val textFallback = parts.filterIsInstance<TextPart>().joinToString("\n") { it.text }.trim()
                    val reason = if (textFallback.isNotBlank()) {
                        "No audio was returned by ${request.model.modelId}. Model message: $textFallback"
                    } else {
                        "No audio bytes were returned by ${request.model.modelId}. Check that this model is enabled on your Firebase AI Logic project."
                    }
                    throw IllegalStateException(reason)
                }

                val lyricsAndPlan = parts
                    .filterIsInstance<TextPart>()
                    .filterNot { it.isThought }
                    .joinToString("\n\n") { it.text.trim() }
                    .trim()

                val thoughtSig = audioPart.thoughtSignature
                    ?: parts.filterIsInstance<TextPart>().firstNotNullOfOrNull { it.thoughtSignature }

                val effectiveMime = audioPart.mimeType.ifBlank { request.outputFormat.mimeType }
                val ext = AiPromptHelpers.extensionForMimeType(effectiveMime)
                val outFile = File(musicCacheDir, "track_${UUID.randomUUID().toString().take(8)}.$ext")
                withContext(Dispatchers.IO) {
                    outFile.writeBytes(audioPart.inlineData)
                }

                GeneratedTrackTurn(
                    prompt = cleanPrompt,
                    model = request.model,
                    filePath = outFile.absolutePath,
                    mimeType = effectiveMime,
                    fileSizeBytes = audioPart.inlineData.size.toLong(),
                    lyricsAndPlan = lyricsAndPlan,
                    thoughtSignature = thoughtSig,
                    isEditTurn = isMultiTurnEdit,
                )
            }
            Result.success(resultTrack)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Lyria generation timed out for ${request.model.modelId}", e)
            Result.failure(
                IllegalStateException("Music generation timed out after ${request.model.timeoutMillis / 1000}s. Try a shorter clip or retry."),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Lyria music generation failed for ${request.model.modelId}", e)
            Result.failure(IllegalStateException(formatHelpfulError(request.model, e), e))
        }
    }

    private fun formatHelpfulError(model: LyriaModel, e: Exception): String {
        val raw = e.localizedMessage ?: e.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            "403" in lower || "app check" in lower ->
                "Access denied for ${model.modelId} (App Check or billing check failed): $raw"
            "404" in lower || "not found" in lower ->
                "${model.modelId} is not available on this backend yet ($raw). Full-song Lyria models require v1beta model access and a billing-enabled project; you can also try Lyria 3 Clip."
            "400" in lower || "invalid" in lower ->
                "Request rejected by ${model.modelId}: $raw"
            raw.isNotBlank() -> raw
            else -> "Music generation failed on ${model.modelId}."
        }
    }

    fun clearCachedTracks() {
        runCatching {
            musicCacheDir.listFiles()?.forEach { it.delete() }
        }
    }
}
