package com.aistudio.birthdayautopilot

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.aistudio.birthdayautopilot.domain.AudioOutputFormat
import com.aistudio.birthdayautopilot.domain.ChatMessage
import com.aistudio.birthdayautopilot.domain.ChatPersonas
import com.aistudio.birthdayautopilot.domain.ChatRole
import com.aistudio.birthdayautopilot.domain.GeminiChatModel
import com.aistudio.birthdayautopilot.domain.GeneratedTrackTurn
import com.aistudio.birthdayautopilot.domain.LyriaModel
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.ui.screens.ChatScreenContent
import com.aistudio.birthdayautopilot.ui.screens.MusicStudioContent
import com.aistudio.birthdayautopilot.ui.theme.BirthdayAutopilotTheme
import com.aistudio.birthdayautopilot.ui.viewmodel.ChatUiState
import com.aistudio.birthdayautopilot.ui.viewmodel.MusicStudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatAndMusicUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `chat screen switches personas, edits system instruction, and sends message`() {
        var state = ChatUiState()
        var sentText = ""
        composeRule.setContent {
            BirthdayAutopilotTheme {
                ChatScreenContent(
                    uiState = state,
                    people = listOf(Person(id = "p1", name = "Asha", birthdayMonth = 5, birthdayDay = 14)),
                    onSelectPersona = { p ->
                        state = state.copy(selectedPersona = p, selectedModel = p.recommendedModel, customSystemInstruction = p.systemInstruction)
                    },
                    onSelectModel = { m -> state = state.copy(selectedModel = m) },
                    onSelectContextPerson = { id -> state = state.copy(selectedPersonId = id) },
                    onUpdateSystemInstruction = { txt -> state = state.copy(customSystemInstruction = txt) },
                    onSendMessage = { txt -> sentText = txt },
                    onStopGeneration = {},
                    onClearChat = {},
                    onOpenMusicStudio = {},
                    onCopyText = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_send_button").assertIsNotEnabled()

        // Switch persona to Speechwriter (Gemini 4 Carbon)
        composeRule.onNodeWithTag("chat_persona_speechwriter").performClick()
        assertEquals(ChatPersonas.SPEECHWRITER, state.selectedPersona)
        assertEquals(GeminiChatModel.CARBON, state.selectedModel)

        // Edit system instruction
        composeRule.onNodeWithTag("chat_system_instruction_button").performClick()
        composeRule.onNodeWithTag("chat_system_instruction_input").performTextClearance()
        composeRule.onNodeWithTag("chat_system_instruction_input").performTextInput("Speak like a warm poet.")
        composeRule.onNodeWithTag("chat_system_instruction_save_button").performClick()
        assertEquals("Speak like a warm poet.", state.customSystemInstruction)

        // Compose and send message
        composeRule.onNodeWithTag("chat_input_field").performTextInput("Write a toast for Asha")
        composeRule.onNodeWithTag("chat_send_button").assertIsEnabled().performClick()
        assertEquals("Write a toast for Asha", sentText)
    }

    @Test
    fun `chat screen renders multi-turn thread and assistant copy action`() {
        var copied = ""
        val state = ChatUiState(
            messages = listOf(
                ChatMessage(id = "u1", role = ChatRole.USER, text = "Need a 2-line wish"),
                ChatMessage(id = "m1", role = ChatRole.MODEL, text = "Happy birthday! Wishing you joy.", modelLabel = "Gemini Helium"),
            ),
        )
        composeRule.setContent {
            BirthdayAutopilotTheme {
                ChatScreenContent(
                    uiState = state,
                    people = emptyList(),
                    onSelectPersona = {},
                    onSelectModel = {},
                    onSelectContextPerson = {},
                    onUpdateSystemInstruction = {},
                    onSendMessage = {},
                    onStopGeneration = {},
                    onClearChat = {},
                    onOpenMusicStudio = {},
                    onCopyText = { copied = it },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Need a 2-line wish").assertIsDisplayed()
        composeRule.onNodeWithText("Happy birthday! Wishing you joy.").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_copy_m1").performClick()
        assertEquals("Happy birthday! Wishing you joy.", copied)
    }

    @Test
    fun `music studio exposes lyria 4 wav and audio ref then switches to lyria 3_5 image input`() {
        var selectedModel = LyriaModel.LYRIA_4
        var format = AudioOutputFormat.WAV
        var generatedAsEdit: Boolean? = null

        val trackWithSig = GeneratedTrackTurn(
            id = "t1",
            prompt = "Acoustic birthday song",
            model = LyriaModel.LYRIA_4,
            filePath = "/tmp/nonexistent.wav",
            mimeType = "audio/wav",
            fileSizeBytes = 1024L,
            lyricsAndPlan = "Verse 1: Happy birthday to you!",
            thoughtSignature = "sig_abc",
        )

        composeRule.setContent {
            BirthdayAutopilotTheme {
                MusicStudioContent(
                    uiState = MusicStudioUiState(
                        selectedModel = LyriaModel.LYRIA_4,
                        outputFormat = format,
                        tracks = listOf(trackWithSig),
                        activeTrackId = "t1",
                    ),
                    people = emptyList(),
                    userTimezone = "UTC",
                    onBack = {},
                    onSelectModel = { selectedModel = it },
                    onSelectFormat = { format = it },
                    onSelectPerson = {},
                    onUpdateStyle = {},
                    onUpdateMood = {},
                    onToggleInstrumental = {},
                    onUpdatePrompt = {},
                    onPickAudio = {},
                    onClearAudio = {},
                    onPickImage = {},
                    onClearImage = {},
                    onGenerate = { generatedAsEdit = it },
                    onCancel = {},
                    onClearError = {},
                    onSelectTrack = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onShareTrack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("music_format_wav").assertIsDisplayed()
        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_attach_audio_button"))
        composeRule.onNodeWithTag("music_attach_audio_button").assertIsDisplayed()
        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_edit_turn_button"))
        composeRule.onNodeWithTag("music_edit_turn_button").performClick()
        assertEquals(true, generatedAsEdit)

        // Switching to Lyria 3.5 invokes callback
        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_model_lyria_3_5"))
        composeRule.onNodeWithTag("music_model_lyria_3_5").performClick()
        assertEquals(LyriaModel.LYRIA_3_5, selectedModel)
    }

    @Test
    fun `music studio shows image picker for lyria 3 clip preview`() {
        var pickedImage = false
        composeRule.setContent {
            BirthdayAutopilotTheme {
                MusicStudioContent(
                    uiState = MusicStudioUiState(selectedModel = LyriaModel.LYRIA_3_CLIP),
                    people = emptyList(),
                    userTimezone = "UTC",
                    onBack = {},
                    onSelectModel = {},
                    onSelectFormat = {},
                    onSelectPerson = {},
                    onUpdateStyle = {},
                    onUpdateMood = {},
                    onToggleInstrumental = {},
                    onUpdatePrompt = {},
                    onPickAudio = {},
                    onClearAudio = {},
                    onPickImage = { pickedImage = true },
                    onClearImage = {},
                    onGenerate = {},
                    onCancel = {},
                    onClearError = {},
                    onSelectTrack = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onShareTrack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_attach_image_button"))
        composeRule.onNodeWithTag("music_attach_image_button").performClick()
        assertTrue(pickedImage)
        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasText("Generate 30s clip"))
        composeRule.onNodeWithText("Generate 30s clip").assertIsDisplayed()
    }
}
