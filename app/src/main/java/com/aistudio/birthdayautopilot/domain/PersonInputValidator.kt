package com.aistudio.birthdayautopilot.domain

import java.time.ZoneId

data class PersonValidationErrors(
    val name: String? = null,
    val birthday: String? = null,
    val birthYear: String? = null,
    val leapDay: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val notes: String? = null,
    val facts: String? = null,
    val timezone: String? = null,
) {
    val isValid: Boolean
        get() = listOf(name, birthday, birthYear, leapDay, phone, email, notes, facts, timezone)
            .all { it == null }
}

object PersonInputValidator {
    private val PHONE_REGEX = Regex("^[0-9+\\-(). ]{6,20}$")
    private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    const val MAX_NAME_LENGTH = 120
    const val MAX_PHONE_LENGTH = 20
    const val MAX_EMAIL_LENGTH = 254
    const val MAX_NOTES_LENGTH = 2000
    const val MAX_FACTS_COUNT = 20
    const val MAX_FACT_LENGTH = 200
    const val MAX_TIMEZONE_LENGTH = 64
    const val MIN_BIRTH_YEAR = 1900
    const val MAX_BIRTH_YEAR = 2199

    fun validate(
        name: String,
        month: Int,
        day: Int,
        birthYearText: String,
        leapDayResolution: LeapDayResolution?,
        phone: String,
        email: String,
        notes: String,
        facts: List<String>,
        timezone: String,
    ): PersonValidationErrors {
        val trimmedName = name.trim()
        val nameError = when {
            trimmedName.isEmpty() -> "Name is required."
            trimmedName.length > MAX_NAME_LENGTH -> "Name must be $MAX_NAME_LENGTH characters or fewer."
            else -> null
        }

        val maxDay = if (month == 2) 29 else BirthdayEngine.daysInMonth(month, 2024)
        val birthdayError = when {
            month !in 1..12 -> "Choose a valid month."
            day !in 1..maxDay -> "Choose a valid day for this month."
            else -> null
        }

        val trimmedYear = birthYearText.trim()
        val parsedYear = trimmedYear.toIntOrNull()
        val birthYearError = when {
            trimmedYear.isEmpty() -> null
            parsedYear == null -> "Enter a 4-digit year."
            parsedYear !in MIN_BIRTH_YEAR..MAX_BIRTH_YEAR -> "Year must be between $MIN_BIRTH_YEAR and $MAX_BIRTH_YEAR."
            month == 2 && day == 29 && !BirthdayEngine.isLeapYear(parsedYear) ->
                "Feb 29 only occurred in leap years ($parsedYear is not a leap year)."
            else -> null
        }

        val leapError = if (month == 2 && day == 29 && leapDayResolution == null) {
            "Choose Feb 28 or Mar 1 for non-leap years."
        } else {
            null
        }

        val trimmedPhone = phone.trim()
        val phoneError = when {
            trimmedPhone.isEmpty() -> null
            trimmedPhone.length > MAX_PHONE_LENGTH || !PHONE_REGEX.matches(trimmedPhone) ->
                "Use 6–20 digits or + - ( ) characters."
            else -> null
        }

        val trimmedEmail = email.trim()
        val emailError = when {
            trimmedEmail.isEmpty() -> null
            trimmedEmail.length > MAX_EMAIL_LENGTH || !EMAIL_REGEX.matches(trimmedEmail) ->
                "Enter a valid email address."
            else -> null
        }

        val notesError = if (notes.length > MAX_NOTES_LENGTH) {
            "Notes must be $MAX_NOTES_LENGTH characters or fewer."
        } else {
            null
        }

        val factsError = when {
            facts.size > MAX_FACTS_COUNT -> "Add up to $MAX_FACTS_COUNT facts."
            facts.any { it.length > MAX_FACT_LENGTH } -> "Each fact must be $MAX_FACT_LENGTH characters or fewer."
            else -> null
        }

        val trimmedTz = timezone.trim()
        val tzError = if (trimmedTz.isNotEmpty()) {
            if (trimmedTz.length > MAX_TIMEZONE_LENGTH) {
                "Timezone ID is too long."
            } else {
                try {
                    ZoneId.of(trimmedTz)
                    null
                } catch (_: Exception) {
                    "Unknown IANA timezone (e.g. America/New_York)."
                }
            }
        } else {
            null
        }

        return PersonValidationErrors(
            name = nameError,
            birthday = birthdayError,
            birthYear = birthYearError,
            leapDay = leapError,
            phone = phoneError,
            email = emailError,
            notes = notesError,
            facts = factsError,
            timezone = tzError,
        )
    }
}
