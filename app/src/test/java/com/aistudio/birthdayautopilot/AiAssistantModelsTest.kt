package com.aistudio.birthdayautopilot

import com.aistudio.birthdayautopilot.domain.AiPromptHelpers
import com.aistudio.birthdayautopilot.domain.AudioOutputFormat
import com.aistudio.birthdayautopilot.domain.ChatPersonas
import com.aistudio.birthdayautopilot.domain.GeminiChatModel
import com.aistudio.birthdayautopilot.domain.LyriaModel
import com.aistudio.birthdayautopilot.domain.MessageTone
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.RelationshipCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiAssistantModelsTest {

    @Test
    fun `lyria models match required IDs and exclude realtime exp`() {
        val ids = LyriaModel.entries.map { it.modelId }
        assertTrue(ids.contains("lyria-4"))
        assertTrue(ids.contains("lyria-3.5"))
        assertTrue(ids.contains("lyria-3-clip-preview"))
        assertFalse(ids.contains("lyria-realtime-exp"))

        assertTrue(LyriaModel.LYRIA_4.supportsWavOutput)
        assertTrue(LyriaModel.LYRIA_4.supportsAudioReference)
        assertTrue(LyriaModel.LYRIA_4.supportsMultiTurnEdit)
        assertFalse(LyriaModel.LYRIA_4.supportsImageInput)

        assertTrue(LyriaModel.LYRIA_3_5.supportsImageInput)
        assertTrue(LyriaModel.LYRIA_3_CLIP.supportsImageInput)
        assertFalse(LyriaModel.LYRIA_3_CLIP.supportsMultiTurnEdit)
    }

    @Test
    fun `gemini chat models and personas cover required model IDs`() {
        val modelIds = GeminiChatModel.entries.map { it.modelId }.toSet()
        assertEquals(
            setOf("gemini-4-carbon", "gemini-4-neon", "gemini-helium", "gemini-3.5-flash-lite"),
            modelIds,
        )
        assertEquals(GeminiChatModel.HELIUM, ChatPersonas.CONCIERGE.recommendedModel)
        assertEquals(GeminiChatModel.CARBON, ChatPersonas.SPEECHWRITER.recommendedModel)
        assertEquals(GeminiChatModel.NEON, ChatPersonas.PARTY_PLANNER.recommendedModel)
        assertEquals(GeminiChatModel.FLASH_LITE, ChatPersonas.QUICK_HELPER.recommendedModel)
        assertTrue(ChatPersonas.ALL.all { it.systemInstruction.isNotBlank() })
    }

    @Test
    fun `extension mapping resolves standard audio mime types`() {
        assertEquals("wav", AiPromptHelpers.extensionForMimeType("audio/wav"))
        assertEquals("wav", AiPromptHelpers.extensionForMimeType("audio/x-wav; charset=utf-8"))
        assertEquals("mp3", AiPromptHelpers.extensionForMimeType("audio/mpeg"))
        assertEquals("ogg", AiPromptHelpers.extensionForMimeType("audio/ogg"))
        assertEquals("m4a", AiPromptHelpers.extensionForMimeType("audio/mp4"))
        assertEquals("audio", AiPromptHelpers.extensionForMimeType("application/octet-stream"))
    }

    @Test
    fun `song prompt incorporates person details, WAV preference, and clip format`() {
        val maya = Person(
            id = "maya",
            name = "Maya",
            birthdayMonth = 6,
            birthdayDay = 15,
            birthYear = 1996,
            relationship = RelationshipCategory.FRIEND,
            preferredTone = MessageTone.WARM,
            importantFacts = listOf("loves matcha", "runs marathons"),
        )
        val wavPrompt = AiPromptHelpers.buildBirthdaySongPrompt(
            person = maya,
            cycleYear = 2026,
            style = "Acoustic pop",
            mood = "Joyful",
            instrumentalOnly = false,
            customIdea = "Sing about Sunday coffee runs",
            outputFormat = AudioOutputFormat.WAV,
            model = LyriaModel.LYRIA_4,
        )
        assertTrue(wavPrompt.contains("Maya"))
        assertTrue(wavPrompt.contains("Turning age: 30"))
        assertTrue(wavPrompt.contains("loves matcha"))
        assertTrue(wavPrompt.contains("48 kHz stereo WAV"))

        val clipPrompt = AiPromptHelpers.buildBirthdaySongPrompt(
            person = null,
            cycleYear = null,
            style = "Lo-fi",
            mood = "Chill",
            instrumentalOnly = true,
            customIdea = "",
            outputFormat = AudioOutputFormat.MP3,
            model = LyriaModel.LYRIA_3_CLIP,
        )
        assertTrue(clipPrompt.contains("Instrumental only"))
        assertTrue(clipPrompt.contains("30-second loopable"))
    }

    @Test
    fun `person chat context returns null when missing and formats details when present`() {
        assertNull(AiPromptHelpers.buildPersonChatContext(null, 2026))
        val sam = Person(
            id = "sam",
            name = "Sam",
            birthdayMonth = 8,
            birthdayDay = 20,
            birthYear = 1990,
            relationship = RelationshipCategory.FAMILY,
            notes = "Prefers handmade cards",
        )
        val ctx = AiPromptHelpers.buildPersonChatContext(sam, 2026)
        assertNotNull(ctx)
        assertTrue(ctx!!.contains("Sam"))
        assertTrue(ctx.contains("Age turning: 36"))
        assertTrue(ctx.contains("handmade cards"))
    }
}
