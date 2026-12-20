package com.aistudio.birthdayautopilot

import com.aistudio.birthdayautopilot.domain.LeapDayResolution
import com.aistudio.birthdayautopilot.domain.PersonInputValidator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonInputValidatorTest {

    @Test
    fun `valid minimal person passes`() {
        val res = PersonInputValidator.validate(
            name = "Asha Rao",
            month = 5,
            day = 14,
            birthYearText = "1993",
            leapDayResolution = null,
            phone = "+1 555 010 2233",
            email = "asha@example.com",
            notes = "Met in college",
            facts = listOf("Loves pottery"),
            timezone = "America/Los_Angeles",
        )
        assertTrue(res.isValid)
    }

    @Test
    fun `blank or oversized name fails`() {
        assertNotNull(
            PersonInputValidator.validate("   ", 1, 1, "", null, "", "", "", emptyList(), "").name,
        )
        assertNotNull(
            PersonInputValidator.validate("A".repeat(121), 1, 1, "", null, "", "", "", emptyList(), "").name,
        )
    }

    @Test
    fun `feb 29 enforces both resolution choice and leap birth year`() {
        val missingRes = PersonInputValidator.validate(
            name = "Leo",
            month = 2,
            day = 29,
            birthYearText = "2000",
            leapDayResolution = null,
            phone = "",
            email = "",
            notes = "",
            facts = emptyList(),
            timezone = "",
        )
        assertFalse(missingRes.isValid)
        assertNotNull(missingRes.leapDay)
        assertNull(missingRes.birthYear)

        val nonLeapYear = PersonInputValidator.validate(
            name = "Leo",
            month = 2,
            day = 29,
            birthYearText = "1995",
            leapDayResolution = LeapDayResolution.FEB28,
            phone = "",
            email = "",
            notes = "",
            facts = emptyList(),
            timezone = "",
        )
        assertFalse(nonLeapYear.isValid)
        assertNotNull(nonLeapYear.birthYear)
    }

    @Test
    fun `invalid phone email timezone and limits fail`() {
        val bad = PersonInputValidator.validate(
            name = "Test",
            month = 1,
            day = 1,
            birthYearText = "1850",
            leapDayResolution = null,
            phone = "abc",
            email = "not-an-email",
            notes = "N".repeat(2001),
            facts = List(21) { "fact" },
            timezone = "Mars/Olympus",
        )
        assertNotNull(bad.birthYear)
        assertNotNull(bad.phone)
        assertNotNull(bad.email)
        assertNotNull(bad.notes)
        assertNotNull(bad.facts)
        assertNotNull(bad.timezone)
    }
}
