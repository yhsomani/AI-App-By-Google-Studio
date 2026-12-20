package com.aistudio.birthdayautopilot.domain

import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

enum class LyriaModel(
    val modelId: String,
    val label: String,
    val badge: String,
    val summary: String,
    val supportsWavOutput: Boolean,
    val supportsAudioReference: Boolean,
    val supportsMultiTurnEdit: Boolean,
    val supportsImageInput: Boolean,
    val timeoutMillis: Long,
) {
    LYRIA_4(
        modelId = "lyria-4",
        label = "Lyria 4",
        badge = "Default · Full song",
        summary = "Full-length songs (45s–5m), WAV output, audio references & multi-turn stem edits.",
        supportsWavOutput = true,
        supportsAudioReference = true,
        supportsMultiTurnEdit = true,
        supportsImageInput = false,
        timeoutMillis = 300_000L,
    ),
    LYRIA_3_5(
        modelId = "lyria-3.5",
        label = "Lyria 3.5",
        badge = "Image-to-music",
        summary = "Full-length songs (~3m) inspired by a photo and text prompt.",
        supportsWavOutput = false,
        supportsAudioReference = false,
        supportsMultiTurnEdit = false,
        supportsImageInput = true,
        timeoutMillis = 300_000L,
    ),
    LYRIA_3_CLIP(
        modelId = "lyria-3-clip-preview",
        label = "Lyria 3 Clip",
        badge = "30s loop",
        summary = "Fast 30-second birthday jingles, voice-note intros, and loops.",
        supportsWavOutput = false,
        supportsAudioReference = false,
        supportsMultiTurnEdit = false,
        supportsImageInput = true,
        timeoutMillis = 180_000L,
    ),
}

enum class AudioOutputFormat(
    val label: String,
    val mimeType: String,
    val fileExtension: String,
) {
    MP3(label = "MP3 (192k)", mimeType = "audio/mpeg", fileExtension = "mp3"),
    WAV(label = "WAV (48 kHz)", mimeType = "audio/wav", fileExtension = "wav"),
}

data class GeneratedTrackTurn(
    val id: String = UUID.randomUUID().toString(),
    val prompt: String,
    val model: LyriaModel,
    val filePath: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val lyricsAndPlan: String = "",
    val thoughtSignature: String? = null,
    val isEditTurn: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

enum class GeminiChatModel(
    val modelId: String,
    val label: String,
    val bestFor: String,
) {
    HELIUM(
        modelId = "gemini-helium",
        label = "Gemini Helium",
        bestFor = "General tasks",
    ),
    CARBON(
        modelId = "gemini-4-carbon",
        label = "Gemini 4 Carbon",
        bestFor = "Deep reasoning",
    ),
    NEON(
        modelId = "gemini-4-neon",
        label = "Gemini 4 Neon",
        bestFor = "Complex planning",
    ),
    FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        label = "Gemini 3.5 Flash-Lite",
        bestFor = "Fast replies",
    ),
}

data class ChatPersona(
    val id: String,
    val title: String,
    val shortLabel: String,
    val description: String,
    val recommendedModel: GeminiChatModel,
    val systemInstruction: String,
)

object ChatPersonas {
    val CONCIERGE = ChatPersona(
        id = "concierge",
        title = "Birthday Concierge",
        shortLabel = "Concierge",
        description = "Balanced helper for gift ideas, warm messages, reminders, and etiquette.",
        recommendedModel = GeminiChatModel.HELIUM,
        systemInstruction = "You are Birthday Concierge inside Birthday Autopilot. Help the user craft thoughtful birthday wishes, pick meaningful gifts, and plan celebrations. Keep responses warm, practical, and concise. Respect the person's relationship closeness and tone preferences whenever provided. Never fabricate personal facts that were not given.",
    )

    val SPEECHWRITER = ChatPersona(
        id = "speechwriter",
        title = "Milestone Speechwriter",
        shortLabel = "Speechwriter",
        description = "Deep-reasoning coach for heartfelt toasts, letters, and milestone tributes.",
        recommendedModel = GeminiChatModel.CARBON,
        systemInstruction = "You are a thoughtful speechwriter and editor helping the user write memorable birthday toasts, milestone letters, and tributes. Think carefully about pacing, emotional resonance, and specific details supplied by the user. Offer structured drafts with optional variations and explain brief editorial choices when helpful.",
    )

    val PARTY_PLANNER = ChatPersona(
        id = "party_planner",
        title = "Party & Surprise Planner",
        shortLabel = "Planner",
        description = "Interactive planner for itineraries, budgets, themes, and group coordination.",
        recommendedModel = GeminiChatModel.NEON,
        systemInstruction = "You are an experienced event and surprise planner. Help the user design birthday schedules, menus, themes, guest checklists, and realistic budgets. Ask clarifying questions when details like guest count, city, or budget are missing, and output actionable checklists when appropriate.",
    )

    val QUICK_HELPER = ChatPersona(
        id = "quick_helper",
        title = "Quick Wish Helper",
        shortLabel = "Quick",
        description = "Snappy short texts, rhymes, captions, and last-minute birthday ideas.",
        recommendedModel = GeminiChatModel.FLASH_LITE,
        systemInstruction = "You are a fast, friendly birthday copywriter. Respond concisely with ready-to-send short messages, captions, or playful rhymes. Keep most responses under 120 words unless asked for more.",
    )

    val ALL = listOf(CONCIERGE, SPEECHWRITER, PARTY_PLANNER, QUICK_HELPER)
}

enum class ChatRole { USER, MODEL }

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val text: String,
    val modelLabel: String? = null,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
)

object AiPromptHelpers {
    const val MAX_INLINE_MEDIA_BYTES = 20L * 1024L * 1024L

    fun extensionForMimeType(mimeType: String): String = when (mimeType.lowercase().substringBefore(';').trim()) {
        "audio/wav", "audio/x-wav", "audio/wave" -> "wav"
        "audio/mpeg", "audio/mp3" -> "mp3"
        "audio/ogg" -> "ogg"
        "audio/flac" -> "flac"
        "audio/mp4", "audio/aac", "audio/m4a" -> "m4a"
        else -> "audio"
    }

    fun buildBirthdaySongPrompt(
        person: Person?,
        cycleYear: Int?,
        style: String,
        mood: String,
        instrumentalOnly: Boolean,
        customIdea: String,
        outputFormat: AudioOutputFormat,
        model: LyriaModel,
    ): String = buildString {
        val cleanIdea = customIdea.trim()
        if (cleanIdea.isNotEmpty()) {
            append(cleanIdea)
            append("\n\n")
        } else {
            append("Create a memorable birthday song")
            if (person != null) append(" for ${person.name}")
            append(".\n\n")
        }
        append("Musical direction:\n")
        if (style.isNotBlank()) append("- Style/genre: $style\n")
        if (mood.isNotBlank()) append("- Mood: $mood\n")
        append(if (instrumentalOnly) "- Instrumental only (no vocals)\n" else "- Include joyful, natural vocals and lyrics\n")
        if (person != null) {
            append("- Recipient: ${person.name} (${person.relationship.displayName})\n")
            val age = cycleYear?.let { BirthdayEngine.ageTurning(person.birthYear, it) }
            if (age != null) append("- Turning age: $age\n")
            if (person.importantFacts.isNotEmpty()) {
                append("- Personal details to weave in subtly: ${person.importantFacts.take(5).joinToString("; ")}\n")
            }
            append("- Tone: ${person.preferredTone.displayName}\n")
        }
        if (model == LyriaModel.LYRIA_3_CLIP) {
            append("- Format: catchy 30-second loopable birthday clip.\n")
        } else if (model == LyriaModel.LYRIA_4 && outputFormat == AudioOutputFormat.WAV) {
            append("- Audio format preference: uncompressed 48 kHz stereo WAV (audio/wav).\n")
        }
        append("Provide a concise song plan and lyrics (if vocal) alongside the audio.")
    }.trim()

    fun buildPersonChatContext(person: Person?, cycleYear: Int?): String? {
        if (person == null) return null
        return buildString {
            append("Context for the currently selected birthday contact (use only if relevant):\n")
            append("- Name: ${person.name}\n")
            append("- Relationship: ${person.relationship.displayName} (${person.relationshipCloseness.displayName})\n")
            val monthLabel = Month.of(person.birthdayMonth.coerceIn(1, 12))
                .getDisplayName(TextStyle.SHORT, Locale.US)
            append("- Birthday: $monthLabel ${person.birthdayDay}\n")
            val age = cycleYear?.let { BirthdayEngine.ageTurning(person.birthYear, it) }
            if (age != null) append("- Age turning: $age\n")
            append("- Preferred tone: ${person.preferredTone.displayName}\n")
            append("- Preferred channel: ${person.preferredDeliveryChannel.displayName}\n")
            append("- Preferred language: ${person.preferredLanguage}\n")
            if (person.importantFacts.isNotEmpty()) {
                append("- Facts: ${person.importantFacts.take(10).joinToString("; ")}\n")
            }
            if (person.notes.isNotBlank()) {
                append("- Notes: ${person.notes.take(400)}\n")
            }
        }.trim()
    }
}
