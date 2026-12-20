package com.aistudio.birthdayautopilot

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.aistudio.birthdayautopilot.domain.ActivityEntry
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.ChatMessage
import com.aistudio.birthdayautopilot.domain.ChatRole
import com.aistudio.birthdayautopilot.domain.DeliveryChannel
import com.aistudio.birthdayautopilot.domain.DeliveryHandoff
import com.aistudio.birthdayautopilot.domain.DeliveryOutcome
import com.aistudio.birthdayautopilot.domain.GeminiChatModel
import com.aistudio.birthdayautopilot.domain.GeneratedTrackTurn
import com.aistudio.birthdayautopilot.domain.LyriaModel
import com.aistudio.birthdayautopilot.domain.MessageDraft
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.UserSettings
import com.aistudio.birthdayautopilot.ui.screens.CalendarScreen
import com.aistudio.birthdayautopilot.ui.screens.ChatScreenContent
import com.aistudio.birthdayautopilot.ui.screens.DashboardScreen
import com.aistudio.birthdayautopilot.ui.screens.HistoryScreen
import com.aistudio.birthdayautopilot.ui.screens.MusicStudioContent
import com.aistudio.birthdayautopilot.ui.screens.PersonFormScreen
import com.aistudio.birthdayautopilot.ui.theme.BirthdayAutopilotTheme
import com.aistudio.birthdayautopilot.ui.viewmodel.ChatUiState
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import com.aistudio.birthdayautopilot.ui.viewmodel.MusicStudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AllScreensInteractiveUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun baseReadyState(
        people: List<Person> = emptyList(),
        activity: List<ActivityEntry> = emptyList(),
    ): MainUiState.Ready {
        val upcoming = BirthdayEngine.buildUpcomingList(people, emptyMap(), emptyMap(), emptyMap(), "UTC")
        return MainUiState.Ready(
            people = people,
            birthdays = emptyList(),
            drafts = emptyList(),
            handoffs = emptyList(),
            settings = UserSettings(userTimezone = "UTC"),
            upcoming = upcoming,
            actionNeeded = upcoming.filter { it.daysUntil <= 7 },
            todayCompleted = emptyList(),
            upcomingNext30 = upcoming.filter { it.daysUntil in 1..30 },
            activityEntries = activity,
            leapRepairNeeded = emptyList(),
        )
    }

    @Test
    fun `dashboard quick actions and settings route trigger expected callbacks`() {
        var openedSettings = false
        var openedChat = false
        var openedMusic = false
        var openedAdd = false
        var openedCalendar = false
        var openedPeople = false
        val today = LocalDate.now()
        val person = Person(id = "maya", name = "Maya Lin", birthdayMonth = today.monthValue, birthdayDay = today.dayOfMonth)

        composeRule.setContent {
            BirthdayAutopilotTheme {
                DashboardScreen(
                    state = baseReadyState(people = listOf(person)),
                    onAddPerson = { openedAdd = true },
                    onOpenCalendar = { openedCalendar = true },
                    onOpenPeople = { openedPeople = true },
                    onOpenSettings = { openedSettings = true },
                    onOpenStudio = { _, _ -> },
                    onEditPerson = {},
                    onOpenChat = { openedChat = true },
                    onOpenMusicStudio = { openedMusic = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_settings_button").performClick()
        assertTrue(openedSettings)

        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("dashboard_ai_chat_button"))
        composeRule.onNodeWithTag("dashboard_ai_chat_button").performClick()
        assertTrue(openedChat)

        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("dashboard_music_studio_button"))
        composeRule.onNodeWithTag("dashboard_music_studio_button").performClick()
        assertTrue(openedMusic)

        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("dashboard_add_person_button"))
        composeRule.onNodeWithTag("dashboard_add_person_button").performClick()
        assertTrue(openedAdd)

        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("dashboard_calendar_button"))
        composeRule.onNodeWithTag("dashboard_calendar_button").performClick()
        assertTrue(openedCalendar)

        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("dashboard_people_button"))
        composeRule.onNodeWithTag("dashboard_people_button").performClick()
        assertTrue(openedPeople)
    }

    @Test
    fun `calendar switches months forward back and resets to today`() {
        val currentMonth = YearMonth.now()
        val fmt = DateTimeFormatter.ofPattern("MMMM yyyy")
        composeRule.setContent {
            BirthdayAutopilotTheme {
                CalendarScreen(
                    state = baseReadyState(),
                    onOpenStudio = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(currentMonth.format(fmt)).assertIsDisplayed()

        composeRule.onNodeWithTag("calendar_next_month").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(currentMonth.plusMonths(1).format(fmt)).assertIsDisplayed()

        composeRule.onNodeWithTag("calendar_prev_month").performClick()
        composeRule.onNodeWithTag("calendar_prev_month").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(currentMonth.minusMonths(1).format(fmt)).assertIsDisplayed()

        composeRule.onNodeWithTag("calendar_today_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(currentMonth.format(fmt)).assertIsDisplayed()
    }

    @Test
    fun `history screen displays populated activity card`() {
        val person = Person(id = "p1", name = "Dev Patel", birthdayMonth = 9, birthdayDay = 3)
        val draft = MessageDraft(id = "d1", birthdayId = "p1_2026", personId = "p1", body = "Happy birthday Dev! Hope it is awesome.")
        val handoff = DeliveryHandoff(
            id = "h1",
            birthdayId = "p1_2026",
            draftId = "d1",
            channel = DeliveryChannel.WHATSAPP,
            outcome = DeliveryOutcome.CONFIRMED,
            atMillis = System.currentTimeMillis(),
        )
        val entry = ActivityEntry(draft = draft, person = person, birthday = null, latestHandoff = handoff)

        composeRule.setContent {
            BirthdayAutopilotTheme {
                HistoryScreen(
                    state = baseReadyState(people = listOf(person), activity = listOf(entry)),
                    onOpenStudio = { _, _ -> },
                    onCopiedMessage = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_list").assertIsDisplayed()
        composeRule.onNodeWithText("Dev Patel").assertIsDisplayed()
        composeRule.onNodeWithText("Happy birthday Dev! Hope it is awesome.").assertIsDisplayed()
    }

    @Test
    fun `person form adds fact chip and saves valid contact`() {
        var saved: Person? = null
        composeRule.setContent {
            BirthdayAutopilotTheme {
                PersonFormScreen(
                    existingPerson = null,
                    onSave = { saved = it },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_name_input").performScrollTo().performTextInput("Elena Vance")
        composeRule.onNodeWithTag("person_phone_input").performScrollTo().performTextInput("+15551234567")
        composeRule.onNodeWithText("More details (tone, facts, channel)").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_fact_input").performScrollTo().performTextInput("Loves espresso")
        composeRule.onNodeWithTag("add_fact_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Loves espresso").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("save_person_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        val result = saved
        assertNotNull(result)
        assertEquals("Elena Vance", result!!.name)
        assertEquals("+15551234567", result.phoneNumber)
        assertEquals(listOf("Loves espresso"), result.importantFacts)
    }

    @Test
    fun `chat screen switches all four gemini models opens music studio and clears thread`() {
        var selectedModel = GeminiChatModel.HELIUM
        var openedMusic = false
        var cleared = false
        composeRule.setContent {
            BirthdayAutopilotTheme {
                ChatScreenContent(
                    uiState = ChatUiState(
                        messages = listOf(ChatMessage(id = "u1", role = ChatRole.USER, text = "Hello")),
                    ),
                    people = emptyList(),
                    onSelectPersona = {},
                    onSelectModel = { selectedModel = it },
                    onSelectContextPerson = {},
                    onUpdateSystemInstruction = {},
                    onSendMessage = {},
                    onStopGeneration = {},
                    onClearChat = { cleared = true },
                    onOpenMusicStudio = { openedMusic = true },
                    onCopyText = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_model_carbon").performClick()
        assertEquals(GeminiChatModel.CARBON, selectedModel)
        composeRule.onNodeWithTag("chat_model_neon").performClick()
        assertEquals(GeminiChatModel.NEON, selectedModel)
        composeRule.onNodeWithTag("chat_model_flash_lite").performClick()
        assertEquals(GeminiChatModel.FLASH_LITE, selectedModel)
        composeRule.onNodeWithTag("chat_model_helium").performClick()
        assertEquals(GeminiChatModel.HELIUM, selectedModel)

        composeRule.onNodeWithTag("chat_open_music_button").performClick()
        assertTrue(openedMusic)
        composeRule.onNodeWithTag("chat_clear_button").performClick()
        assertTrue(cleared)
    }

    @Test
    fun `music studio toggles instrumental play share and dismisses error banner`() {
        var instrumental = false
        var toggledPlay = false
        var shared = false
        var errorDismissed = false
        val track = GeneratedTrackTurn(
            id = "t1",
            prompt = "Celebration loop",
            model = LyriaModel.LYRIA_3_CLIP,
            filePath = "/tmp/sample.mp3",
            mimeType = "audio/mpeg",
            fileSizeBytes = 2048L,
        )
        composeRule.setContent {
            BirthdayAutopilotTheme {
                MusicStudioContent(
                    uiState = MusicStudioUiState(
                        selectedModel = LyriaModel.LYRIA_4,
                        tracks = listOf(track),
                        activeTrackId = "t1",
                        errorMessage = "Backend returned HTTP 404",
                    ),
                    people = emptyList(),
                    userTimezone = "UTC",
                    onBack = {},
                    onSelectModel = {},
                    onSelectFormat = {},
                    onSelectPerson = {},
                    onUpdateStyle = {},
                    onUpdateMood = {},
                    onToggleInstrumental = { instrumental = it },
                    onUpdatePrompt = {},
                    onPickAudio = {},
                    onClearAudio = {},
                    onPickImage = {},
                    onClearImage = {},
                    onGenerate = {},
                    onCancel = {},
                    onClearError = { errorDismissed = true },
                    onSelectTrack = {},
                    onTogglePlayPause = { toggledPlay = true },
                    onSeekTo = {},
                    onShareTrack = { shared = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_instrumental_switch"))
        composeRule.onNodeWithTag("music_instrumental_switch").performClick()
        assertTrue(instrumental)

        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_error_banner"))
        composeRule.onNodeWithText("Backend returned HTTP 404").assertIsDisplayed()
        composeRule.onNodeWithText("Dismiss").performClick()
        assertTrue(errorDismissed)

        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_play_pause_button"))
        composeRule.onNodeWithTag("music_play_pause_button").performClick()
        assertTrue(toggledPlay)

        composeRule.onNodeWithTag("music_studio_list").performScrollToNode(hasTestTag("music_share_button"))
        composeRule.onNodeWithTag("music_share_button").performClick()
        assertTrue(shared)
    }
}
