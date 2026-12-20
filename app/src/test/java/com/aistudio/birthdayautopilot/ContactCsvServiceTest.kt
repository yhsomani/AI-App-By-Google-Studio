package com.aistudio.birthdayautopilot

import com.aistudio.birthdayautopilot.domain.ContactCsvService
import com.aistudio.birthdayautopilot.domain.DeliveryChannel
import com.aistudio.birthdayautopilot.domain.LeapDayResolution
import com.aistudio.birthdayautopilot.domain.MessageTone
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.RelationshipCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactCsvServiceTest {

    @Test
    fun `exportCsv neutralizes formula injection including malicious phone payloads`() {
        val people = listOf(
            Person(
                id = "p1",
                name = "=SUM(A1:A2)",
                birthdayMonth = 4,
                birthdayDay = 10,
                phoneNumber = "=CMD|' /C calc'!A0",
                notes = "@malicious, \"quoted\"\nline2",
            ),
            Person(
                id = "p2",
                name = "Safe User",
                birthdayMonth = 8,
                birthdayDay = 20,
                phoneNumber = "+1 555 010 2233",
            ),
            Person(
                id = "p3",
                name = "Deleted",
                birthdayMonth = 1,
                birthdayDay = 1,
                deletedAtMillis = 1234L,
            ),
        )

        val csv = ContactCsvService.exportCsv(people)
        assertTrue(csv.contains("'=SUM(A1:A2)"))
        assertTrue(csv.contains("'=CMD|' /C calc'!A0"))
        assertTrue(csv.contains("\"'@malicious, \"\"quoted\"\"\nline2\""))
        assertTrue(csv.contains("+1 555 010 2233"))
        assertFalse(csv.contains("Deleted"))
    }

    @Test
    fun `round trip export and parse preserves fields and detects duplicates`() {
        val original = Person(
            id = "p1",
            name = "Asha Rao",
            birthdayMonth = 5,
            birthdayDay = 14,
            birthYear = 1993,
            phoneNumber = "+1 555 010 2233",
            relationship = RelationshipCategory.FAMILY,
            preferredTone = MessageTone.EMOTIONAL,
            preferredDeliveryChannel = DeliveryChannel.WHATSAPP,
            importantFacts = listOf("Pottery", "Coffee"),
            notes = "Sister's best friend, lives in Seattle",
        )
        val csv = ContactCsvService.exportCsv(listOf(original))
        val fresh = ContactCsvService.parseCsv(csv, emptyList())
        assertEquals(1, fresh.candidates.size)
        val imported = fresh.candidates.first()
        assertFalse(imported.isDuplicate)
        assertEquals("Asha Rao", imported.person.name)
        assertEquals(RelationshipCategory.FAMILY, imported.person.relationship)
        assertEquals(listOf("Pottery", "Coffee"), imported.person.importantFacts)

        val dup = ContactCsvService.parseCsv(csv, listOf(original))
        assertTrue(dup.candidates.first().isDuplicate)
    }

    @Test
    fun `parseCsv flags leap day needing repair and enforces row cap`() {
        val csv = "name,birthday\nLeap Friend,2000-02-29\nFixed Leap,02/29"
        val preview = ContactCsvService.parseCsv(csv, emptyList())
        assertEquals(2, preview.candidates.size)
        assertTrue(preview.candidates[0].needsLeapDayRepair)
        assertTrue(preview.candidates[1].needsLeapDayRepair)

        val tooMany = buildString {
            appendLine("name,month,day")
            repeat(1001) { appendLine("Person $it,1,1") }
        }
        val capped = ContactCsvService.parseCsv(tooMany, emptyList())
        assertNotNull(capped.errorMessage)
    }

    @Test
    fun `parseCsv supports explicit leap day resolution column`() {
        val csv = "name,birthday_month,birthday_day,leap_day_resolution\nSam,2,29,mar1"
        val preview = ContactCsvService.parseCsv(csv, emptyList())
        assertEquals(LeapDayResolution.MAR1, preview.candidates.first().person.leapDayResolution)
        assertFalse(preview.candidates.first().needsLeapDayRepair)
    }
}
