package com.aistudio.birthdayautopilot.domain

import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object BirthdayEngine {
    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun resolveZoneId(recipientTimezone: String?, userTimezone: String?): ZoneId {
        for (tz in listOfNotNull(recipientTimezone?.takeIf { it.isNotBlank() }, userTimezone?.takeIf { it.isNotBlank() })) {
            try {
                return ZoneId.of(tz)
            } catch (_: Exception) {
                // Fallback to next candidate
            }
        }
        return ZoneId.systemDefault()
    }

    fun todayFor(
        recipientTimezone: String?,
        userTimezone: String?,
        nowInstant: Instant = Instant.now(),
    ): LocalDate = nowInstant.atZone(resolveZoneId(recipientTimezone, userTimezone)).toLocalDate()

    fun resolveBirthdayDateForYear(
        month: Int,
        day: Int,
        year: Int,
        leapDayResolution: LeapDayResolution?,
    ): LocalDate? {
        if (month == 2 && day == 29 && !isLeapYear(year)) {
            return when (leapDayResolution) {
                LeapDayResolution.FEB28 -> LocalDate.of(year, Month.FEBRUARY, 28)
                LeapDayResolution.MAR1 -> LocalDate.of(year, Month.MARCH, 1)
                null -> null
            }
        }
        return try {
            LocalDate.of(year, month, day)
        } catch (_: Exception) {
            null
        }
    }

    fun nextOccurrence(
        person: Person,
        userTimezone: String? = null,
        nowInstant: Instant = Instant.now(),
    ): Pair<LocalDate, Int>? {
        val today = todayFor(person.timezone, userTimezone, nowInstant)
        val thisYear = resolveBirthdayDateForYear(
            person.birthdayMonth,
            person.birthdayDay,
            today.year,
            person.leapDayResolution,
        ) ?: return null

        val nextDate = if (!thisYear.isBefore(today)) {
            thisYear
        } else {
            resolveBirthdayDateForYear(
                person.birthdayMonth,
                person.birthdayDay,
                today.year + 1,
                person.leapDayResolution,
            ) ?: return null
        }

        val daysUntil = ChronoUnit.DAYS.between(today, nextDate).toInt()
        return nextDate to daysUntil
    }

    fun ageTurning(birthYear: Int?, cycleYear: Int): Int? {
        if (birthYear == null || birthYear > cycleYear) return null
        return cycleYear - birthYear
    }

    fun birthdayIdFor(personId: String, cycleYear: Int): String = "${personId}_$cycleYear"

    fun buildUpcomingList(
        people: List<Person>,
        birthdaysById: Map<String, Birthday>,
        draftsByBirthdayId: Map<String, MessageDraft>,
        latestHandoffsByBirthdayId: Map<String, DeliveryHandoff>,
        userTimezone: String? = null,
        nowInstant: Instant = Instant.now(),
    ): List<NextBirthdayResult> {
        return people
            .filter { !it.isDeleted && it.hasResolvableBirthday }
            .mapNotNull { person ->
                val (nextDate, daysUntil) = nextOccurrence(person, userTimezone, nowInstant)
                    ?: return@mapNotNull null
                val cycleYear = nextDate.year
                val bId = birthdayIdFor(person.id, cycleYear)
                NextBirthdayResult(
                    person = person,
                    nextDate = nextDate,
                    daysUntil = daysUntil,
                    ageTurning = ageTurning(person.birthYear, cycleYear),
                    cycleYear = cycleYear,
                    birthdayId = bId,
                    birthday = birthdaysById[bId],
                    draft = draftsByBirthdayId[bId],
                    latestHandoff = latestHandoffsByBirthdayId[bId],
                )
            }
            .sortedWith(compareBy<NextBirthdayResult> { it.daysUntil }.thenBy { it.person.name.lowercase() })
    }

    fun birthdaysOnDate(
        people: List<Person>,
        date: LocalDate,
        birthdaysById: Map<String, Birthday>,
        draftsByBirthdayId: Map<String, MessageDraft>,
        latestHandoffsByBirthdayId: Map<String, DeliveryHandoff>,
        userTimezone: String? = null,
        nowInstant: Instant = Instant.now(),
    ): List<NextBirthdayResult> {
        val defaultToday = todayFor(null, userTimezone, nowInstant)
        return people
            .filter { !it.isDeleted && it.hasResolvableBirthday }
            .mapNotNull { person ->
                val resolved = resolveBirthdayDateForYear(
                    person.birthdayMonth,
                    person.birthdayDay,
                    date.year,
                    person.leapDayResolution,
                ) ?: return@mapNotNull null
                if (resolved != date) return@mapNotNull null
                val today = if (!person.timezone.isNullOrBlank()) {
                    todayFor(person.timezone, userTimezone, nowInstant)
                } else {
                    defaultToday
                }
                val bId = birthdayIdFor(person.id, date.year)
                NextBirthdayResult(
                    person = person,
                    nextDate = resolved,
                    daysUntil = ChronoUnit.DAYS.between(today, resolved).toInt(),
                    ageTurning = ageTurning(person.birthYear, date.year),
                    cycleYear = date.year,
                    birthdayId = bId,
                    birthday = birthdaysById[bId],
                    draft = draftsByBirthdayId[bId],
                    latestHandoff = latestHandoffsByBirthdayId[bId],
                )
            }
            .sortedBy { it.person.name.lowercase() }
    }

    fun daysInMonth(month: Int, year: Int = 2024): Int = when (month) {
        2 -> if (isLeapYear(year)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    fun formatDaysUntil(daysUntil: Int): String = when {
        daysUntil == 0 -> "Today"
        daysUntil == 1 -> "Tomorrow"
        daysUntil > 1 -> "In $daysUntil days"
        else -> "${-daysUntil}d ago"
    }
}
