package com.aistudio.birthdayautopilot

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.UserSettings
import com.aistudio.birthdayautopilot.ui.screens.DashboardScreen
import com.aistudio.birthdayautopilot.ui.screens.OnboardingScreen
import com.aistudio.birthdayautopilot.ui.screens.PeopleScreen
import com.aistudio.birthdayautopilot.ui.screens.PersonFormScreen
import com.aistudio.birthdayautopilot.ui.theme.BirthdayAutopilotTheme
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComposeUiSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun emptyReadyState() = MainUiState.Ready(
        people = emptyList(),
        birthdays = emptyList(),
        drafts = emptyList(),
        handoffs = emptyList(),
        settings = UserSettings(),
        upcoming = emptyList(),
        actionNeeded = emptyList(),
        todayCompleted = emptyList(),
        upcomingNext30 = emptyList(),
        activityEntries = emptyList(),
        leapRepairNeeded = emptyList(),
    )

    @Test
    fun `dashboard empty state displays CTA and quick actions`() {
        var addedClicked = false
        composeRule.setContent {
            BirthdayAutopilotTheme {
                DashboardScreen(
                    state = emptyReadyState(),
                    onAddPerson = { addedClicked = true },
                    onOpenCalendar = {},
                    onOpenPeople = {},
                    onOpenSettings = {},
                    onOpenStudio = { _, _ -> },
                    onEditPerson = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No birthdays tracked yet").assertIsDisplayed()
        composeRule.onNodeWithText("Add first birthday").performClick()
        assertTrue(addedClicked)
    }

    @Test
    fun `people screen filters contacts via search input`() {
        val asha = Person(id = "p1", name = "Asha Rao", birthdayMonth = 5, birthdayDay = 14)
        val dev = Person(id = "p2", name = "Dev Patel", birthdayMonth = 9, birthdayDay = 3)
        val state = emptyReadyState().copy(
            people = listOf(asha, dev),
            upcoming = BirthdayEngine.buildUpcomingList(
                listOf(asha, dev),
                emptyMap(),
                emptyMap(),
                emptyMap(),
                "UTC",
                Instant.parse("2026-01-01T00:00:00Z"),
            ),
        )
        composeRule.setContent {
            BirthdayAutopilotTheme {
                PeopleScreen(
                    state = state,
                    onAddPerson = {},
                    onEditPerson = {},
                    onDeletePerson = {},
                    onOpenStudioForPerson = { _, _ -> },
                    onLoadDeviceContacts = { emptyList() },
                    onParseCsv = { emptyList<com.aistudio.birthdayautopilot.domain.CsvImportCandidate>() to null },
                    onImportPeople = {},
                    onExportCsv = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Asha Rao").assertIsDisplayed()
        composeRule.onNodeWithText("Dev Patel").assertIsDisplayed()
        composeRule.onNodeWithTag("people_search_input").performTextInput("Asha")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Asha Rao").assertIsDisplayed()
        composeRule.onNodeWithText("Dev Patel").assertDoesNotExist()
    }

    @Test
    fun `person form validates required name before saving`() {
        var saved = false
        composeRule.setContent {
            BirthdayAutopilotTheme {
                PersonFormScreen(
                    existingPerson = null,
                    onSave = { saved = true },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("save_person_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Name is required.").performScrollTo().assertIsDisplayed()
        assertTrue(!saved)
    }

    @Test
    fun `onboarding skip button triggers finish`() {
        var finished = false
        composeRule.setContent {
            BirthdayAutopilotTheme {
                OnboardingScreen(isReplay = false, onFinish = { finished = true })
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()
        assertTrue(finished)
    }
}
