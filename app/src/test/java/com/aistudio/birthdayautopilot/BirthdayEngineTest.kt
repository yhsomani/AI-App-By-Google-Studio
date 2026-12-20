package com.aistudio.birthdayautopilot

import com.aistudio.birthdayautopilot.domain.Birthday
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.BirthdayStatus
import com.aistudio.birthdayautopilot.domain.LeapDayResolution
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.QuietHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BirthdayEngineTest {

    @Test
    fun `isLeapYear follows Gregorian rules`() {
        assertTrue(BirthdayEngine.isLeapYear(2024))
        assertTrue(BirthdayEngine.isLeapYear(2000))
        assertFalse(BirthdayEngine.isLeapYear(1900))
        assertFalse(BirthdayEngine.isLeapYear(2026))
    }

    @Test
    fun `resolveBirthdayDateForYear handles Feb 29 repair rules`() {
        assertNull(BirthdayEngine.resolveBirthdayDateForYear(2, 29, 2026, null))
        assertEquals(
            LocalDate.of(2026, 2, 28),
            BirthdayEngine.resolveBirthdayDateForYear(2, 29, 2026, LeapDayResolution.FEB28),
        )
        assertEquals(
            LocalDate.of(2026, 3, 1),
            BirthdayEngine.resolveBirthdayDateForYear(2, 29, 2026, LeapDayResolution.MAR1),
        )
        assertEquals(
            LocalDate.of(2028, 2, 29),
            BirthdayEngine.resolveBirthdayDateForYear(2, 29, 2028, LeapDayResolution.MAR1),
        )
    }

    @Test
    fun `nextOccurrence rolls over past birthdays and respects timezones`() {
        val now = Instant.parse("2026-06-15T23:30:00Z")
        val pastInUtc = Person(id = "p1", name = "Asha", birthdayMonth = 6, birthdayDay = 15, timezone = "UTC")
        assertEquals(LocalDate.of(2026, 6, 15) to 0, BirthdayEngine.nextOccurrence(pastInUtc, "UTC", now))

        // In Tokyo (UTC+9), it is already June 16, so June 15 rolled over to 2027.
        val pastInTokyo = pastInUtc.copy(timezone = "Asia/Tokyo")
        assertEquals(LocalDate.of(2027, 6, 15) to 364, BirthdayEngine.nextOccurrence(pastInTokyo, "UTC", now))
    }

    @Test
    fun `buildUpcomingList sorts soonest first and excludes deleted or unresolved leap day`() {
        val now = Instant.parse("2026-06-01T12:00:00Z")
        val pSoon = Person(id = "p1", name = "Zara", birthdayMonth = 6, birthdayDay = 3)
        val pToday = Person(id = "p2", name = "Ben", birthdayMonth = 6, birthdayDay = 1)
        val pDeleted = Person(id = "p3", name = "Gone", birthdayMonth = 6, birthdayDay = 1, deletedAtMillis = 100L)
        val pUnresolved = Person(id = "p4", name = "Leap", birthdayMonth = 2, birthdayDay = 29, leapDayResolution = null)

        val list = BirthdayEngine.buildUpcomingList(
            people = listOf(pSoon, pToday, pDeleted, pUnresolved),
            birthdaysById = mapOf("p2_2026" to Birthday(id = "p2_2026", personId = "p2", cycleYear = 2026, status = BirthdayStatus.COMPLETED)),
            draftsByBirthdayId = emptyMap(),
            latestHandoffsByBirthdayId = emptyMap(),
            userTimezone = "UTC",
            nowInstant = now,
        )

        assertEquals(listOf("p2", "p1"), list.map { it.person.id })
        assertTrue(list.first().isToday)
        assertTrue(list.first().isCompleted)
        assertEquals(2, list.last().daysUntil)
    }

    @Test
    fun `ageTurning guards against missing or future birth years`() {
        assertNull(BirthdayEngine.ageTurning(null, 2026))
        assertNull(BirthdayEngine.ageTurning(2030, 2026))
        assertEquals(33, BirthdayEngine.ageTurning(1993, 2026))
    }

    @Test
    fun `birthdaysOnDate uses injected instant and timezone`() {
        val now = Instant.parse("2026-05-10T10:00:00Z")
        val alice = Person(id = "a", name = "Alice", birthdayMonth = 5, birthdayDay = 14, birthYear = 1996)
        val matches = BirthdayEngine.birthdaysOnDate(
            people = listOf(alice),
            date = LocalDate.of(2026, 5, 14),
            birthdaysById = emptyMap(),
            draftsByBirthdayId = emptyMap(),
            latestHandoffsByBirthdayId = emptyMap(),
            userTimezone = "UTC",
            nowInstant = now,
        )
        assertEquals(1, matches.size)
        assertEquals(4, matches.first().daysUntil)
        assertEquals(30, matches.first().ageTurning)
    }

    @Test
    fun `quietHours handles overnight and same-day windows`() {
        val overnight = QuietHours(enabled = true, startMinutes = 22 * 60, endMinutes = 8 * 60)
        assertTrue(overnight.containsMinute(23 * 60))
        assertTrue(overnight.containsMinute(7 * 60 + 59))
        assertFalse(overnight.containsMinute(8 * 60))
        assertFalse(overnight.containsMinute(12 * 60))

        val disabled = overnight.copy(enabled = false)
        assertFalse(disabled.containsMinute(23 * 60))

        assertEquals("22:00 – 08:00", overnight.formattedWindow())
    }
}
