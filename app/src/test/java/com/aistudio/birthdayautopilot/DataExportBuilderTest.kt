package com.aistudio.birthdayautopilot

import com.aistudio.birthdayautopilot.domain.Birthday
import com.aistudio.birthdayautopilot.domain.DataExportBuilder
import com.aistudio.birthdayautopilot.domain.DataExportEnvelope
import com.aistudio.birthdayautopilot.domain.DeliveryHandoff
import com.aistudio.birthdayautopilot.domain.MessageDraft
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.UserSettings
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DataExportBuilderTest {
    @Test
    fun `buildJsonExport emits v1 envelope and excludes soft-deleted contacts`() {
        val raw = DataExportBuilder.buildJsonExport(
            people = listOf(
                Person(id = "p1", name = "Active", birthdayMonth = 3, birthdayDay = 12),
                Person(id = "p2", name = "Deleted", birthdayMonth = 4, birthdayDay = 1, deletedAtMillis = 999L),
            ),
            birthdays = listOf(Birthday(id = "p1_2026", personId = "p1", cycleYear = 2026, dateIso = "2026-03-12")),
            drafts = listOf(MessageDraft(id = "p1_2026", birthdayId = "p1_2026", personId = "p1", body = "Cheers!")),
            handoffs = listOf(DeliveryHandoff(id = "h1", birthdayId = "p1_2026", draftId = "p1_2026", bodyHash = "a".repeat(64))),
            settings = UserSettings(reminderHour = 10, reminderMinute = 30),
        )
        val parsed = Json.decodeFromString<DataExportEnvelope>(raw)
        assertEquals(1, parsed.schemaVersion)
        assertEquals("Birthday Autopilot", parsed.app)
        assertEquals(1, parsed.people.size)
        assertEquals("Active", parsed.people.first().name)
        assertFalse(raw.contains("\"Deleted\""))
        assertEquals(10, parsed.settings.reminderHour)
        assertEquals(30, parsed.settings.reminderMinute)
    }
}
