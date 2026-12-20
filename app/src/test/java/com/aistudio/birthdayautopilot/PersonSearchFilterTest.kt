package com.aistudio.birthdayautopilot

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.PersonSearchFilter
import com.aistudio.birthdayautopilot.domain.RelationshipCategory
import com.aistudio.birthdayautopilot.domain.UserSettings
import com.aistudio.birthdayautopilot.ui.screens.DashboardScreen
import com.aistudio.birthdayautopilot.ui.screens.PeopleScreen
import com.aistudio.birthdayautopilot.ui.theme.BirthdayAutopilotTheme
import com.aistudio.birthdayautopilot.ui.viewmodel.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonSearchFilterTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val asha = Person(
        id = "p1",
        name = "Asha Rao",
        birthdayMonth = 5,
        birthdayDay = 14,
        phoneNumber = "+1 (555) 234-5678",
        relationship = RelationshipCategory.FRIEND,
        importantFacts = listOf("Loves espresso"),
    )
    private val dev = Person(
        id = "p2",
        name = "Dev Patel",
        birthdayMonth = 9,
        birthdayDay = 3,
        phoneNumber = "+91 98765 43210",
        relationship = RelationshipCategory.FAMILY,
        importantFacts = listOf("Marathon runner"),
    )
    private val nina = Person(
        id = "p3",
        name = "Nina Kim",
        birthdayMonth = 5,
        birthdayDay = 29,
        phoneNumber = null,
        relationship = RelationshipCategory.COLLEAGUE,
    )

    private fun readyState(people: List<Person>): MainUiState.Ready {
        val upcoming = BirthdayEngine.buildUpcomingList(
            people = people,
            birthdaysById = emptyMap(),
            draftsByBirthdayId = emptyMap(),
            latestHandoffsByBirthdayId = emptyMap(),
            userTimezone = "UTC",
            nowInstant = Instant.parse("2026-01-01T00:00:00Z"),
        )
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
            activityEntries = emptyList(),
            leapRepairNeeded = emptyList(),
        )
    }

    @Test
    fun `matches name, formatted phone, digit-only phone, and optional secondary fields`() {
        val all = listOf(asha, dev, nina)

        // Empty / whitespace returns all
        assertEquals(all, PersonSearchFilter.filterPeople(all, "   "))

        // Case-insensitive name match
        assertEquals(listOf(asha), PersonSearchFilter.filterPeople(all, "asha"))
        assertEquals(listOf(dev), PersonSearchFilter.filterPeople(all, "PATEL"))

        // Literal formatted phone match and punctuation-tolerant digit match
        assertEquals(listOf(asha), PersonSearchFilter.filterPeople(all, "555-234"))
        assertEquals(listOf(asha), PersonSearchFilter.filterPeople(all, "555234"))
        assertEquals(listOf(asha), PersonSearchFilter.filterPeople(all, "15552345678"))
        assertEquals(listOf(dev), PersonSearchFilter.filterPeople(all, "+9198765"))
        assertEquals(listOf(dev), PersonSearchFilter.filterPeople(all, "98765 43210"))

        // Mixed alphanumeric query does not falsely match phone digits
        assertFalse(PersonSearchFilter.matches(asha, "nina5", includeSecondaryFields = false))

        // Secondary fields included only when requested
        assertEquals(listOf(dev), PersonSearchFilter.filterPeople(all, "marathon", includeSecondaryFields = true))
        assertTrue(PersonSearchFilter.filterPeople(all, "marathon", includeSecondaryFields = false).isEmpty())
        assertEquals(listOf(dev), PersonSearchFilter.filterPeople(all, "family", includeSecondaryFields = true))
        assertTrue(PersonSearchFilter.filterPeople(all, "family", includeSecondaryFields = false).isEmpty())

        // Combined filters
        assertEquals(
            listOf(asha),
            PersonSearchFilter.filterPeople(all, "555", relationship = RelationshipCategory.FRIEND, month = 5),
        )
        assertTrue(
            PersonSearchFilter.filterPeople(all, "555", relationship = RelationshipCategory.FAMILY, month = 5).isEmpty(),
        )

        // Null phone safely returns false
        assertFalse(PersonSearchFilter.matchesPhone(null, "555"))
        assertFalse(PersonSearchFilter.matchesPhone("", "555"))
    }

    @Test
    fun `people screen filters instantly by phone digits and clears search`() {
        composeRule.setContent {
            BirthdayAutopilotTheme {
                PeopleScreen(
                    state = readyState(listOf(asha, dev, nina)),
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

        // Search by digits ignoring parentheses/spaces/dashes
        composeRule.onNodeWithTag("people_search_input").performTextInput("555234")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Asha Rao").assertIsDisplayed()
        composeRule.onNodeWithText("+1 (555) 234-5678").assertIsDisplayed()
        composeRule.onNodeWithText("Dev Patel").assertDoesNotExist()
        composeRule.onNodeWithText("Nina Kim").assertDoesNotExist()

        // Clear button restores full list
        composeRule.onNodeWithTag("people_search_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dev Patel").assertIsDisplayed()
        composeRule.onNodeWithText("Nina Kim").assertIsDisplayed()

        // No-match empty state offers Clear search
        composeRule.onNodeWithTag("people_search_input").performTextInput("0000000")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No matching people").assertIsDisplayed()
        composeRule.onNodeWithText("Clear search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Asha Rao").assertIsDisplayed()
    }

    @Test
    fun `dashboard instant search finds contacts by name or phone beyond 30 days`() {
        var openedPersonId: String? = null
        composeRule.setContent {
            BirthdayAutopilotTheme {
                DashboardScreen(
                    state = readyState(listOf(asha, dev, nina)),
                    onAddPerson = {},
                    onOpenCalendar = {},
                    onOpenPeople = {},
                    onOpenSettings = {},
                    onOpenStudio = { _, personId -> openedPersonId = personId },
                    onEditPerson = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Search by phone digits finds Dev (Sept birthday, well past 30 days from Jan 1)
        composeRule.onNodeWithTag("dashboard_search_input").performTextInput("9876543")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Matches (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Dev Patel").assertIsDisplayed()
        composeRule.onNodeWithText("+91 98765 43210").assertIsDisplayed()
        composeRule.onNodeWithText("Asha Rao").assertDoesNotExist()

        // Clicking matching result opens Message Studio for that person
        composeRule.onNodeWithText("Dev Patel").performClick()
        assertEquals("p2", openedPersonId)

        // Switching query to name updates matches instantly
        composeRule.onNodeWithTag("dashboard_search_input").performTextClearance()
        composeRule.onNodeWithTag("dashboard_search_input").performTextInput("nina")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Matches (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Nina Kim").assertIsDisplayed()
        composeRule.onNodeWithText("Dev Patel").assertDoesNotExist()

        // Clearing search exits match mode
        composeRule.onNodeWithTag("dashboard_search_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Matches (1)").assertDoesNotExist()
    }
}
