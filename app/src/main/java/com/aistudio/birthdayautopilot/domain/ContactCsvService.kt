package com.aistudio.birthdayautopilot.domain

import java.time.LocalDate

data class CsvImportCandidate(
    val rowNumber: Int,
    val person: Person,
    val duplicateReason: String? = null,
    val needsLeapDayRepair: Boolean = false,
) {
    val isDuplicate: Boolean get() = duplicateReason != null
}

data class CsvImportPreview(
    val candidates: List<CsvImportCandidate>,
    val skippedRows: Int,
    val errorMessage: String? = null,
)

object ContactCsvService {
    private const val MAX_BYTES = 1_000_000
    private const val MAX_ROWS = 1_000
    private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r')

    private val HEADER = listOf(
        "name",
        "birthday_month",
        "birthday_day",
        "birth_year",
        "leap_day_resolution",
        "phone",
        "email",
        "relationship",
        "closeness",
        "language",
        "preferred_tone",
        "preferred_channel",
        "important_facts",
        "notes",
        "timezone",
    )

    fun exportCsv(people: List<Person>): String {
        val sb = StringBuilder()
        sb.appendLine(HEADER.joinToString(",") { escapeCell(it, isPhone = false) })
        people.filter { !it.isDeleted }.forEach { p ->
            val row = listOf(
                p.name to false,
                p.birthdayMonth.toString() to false,
                p.birthdayDay.toString() to false,
                (p.birthYear?.toString() ?: "") to false,
                (p.leapDayResolution?.wire ?: "") to false,
                (p.phoneNumber ?: "") to true,
                (p.email ?: "") to false,
                p.relationship.wire to false,
                p.relationshipCloseness.wire to false,
                p.preferredLanguage to false,
                p.preferredTone.wire to false,
                p.preferredDeliveryChannel.wire to false,
                p.importantFacts.joinToString(" | ") to false,
                p.notes to false,
                (p.timezone ?: "") to false,
            )
            sb.appendLine(row.joinToString(",") { (v, isPhone) -> escapeCell(v, isPhone) })
        }
        return sb.toString()
    }

    private val SAFE_PHONE_PREFIX_REGEX = Regex("^\\+[0-9\\s\\-().]+$")

    private fun escapeCell(value: String, isPhone: Boolean): String {
        val allowRawPlusPhone = isPhone && SAFE_PHONE_PREFIX_REGEX.matches(value)
        val safe = if (!allowRawPlusPhone && value.isNotEmpty() && value[0] in FORMULA_PREFIXES) {
            "'$value"
        } else {
            value
        }
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    private fun unescapeFormula(value: String, isPhone: Boolean): String {
        if (isPhone) return value
        return if (value.length >= 2 && value[0] == '\'' && value[1] in FORMULA_PREFIXES) {
            value.drop(1)
        } else {
            value
        }
    }

    fun parseCsv(rawCsv: String, existingPeople: List<Person>): CsvImportPreview {
        if (rawCsv.toByteArray().size > MAX_BYTES) {
            return CsvImportPreview(emptyList(), 0, "CSV file exceeds 1 MB limit.")
        }
        val rows = parseRfc4180(rawCsv)
        if (rows.isEmpty()) {
            return CsvImportPreview(emptyList(), 0, "CSV file is empty.")
        }
        if (rows.size - 1 > MAX_ROWS) {
            return CsvImportPreview(emptyList(), 0, "CSV file exceeds $MAX_ROWS rows.")
        }

        val headerIndex = rows.first()
            .mapIndexed { idx, col -> normalizeHeader(col) to idx }
            .toMap()

        fun cell(row: List<String>, aliases: List<String>, isPhone: Boolean = false): String {
            for (a in aliases) {
                val idx = headerIndex[a]
                if (idx != null && idx < row.size) {
                    return unescapeFormula(row[idx].trim(), isPhone)
                }
            }
            return ""
        }

        val activeExisting = existingPeople.filter { !it.isDeleted }
        val seenNames = activeExisting.map { it.name.trim().lowercase() }.toMutableSet()
        val seenPhones = activeExisting.mapNotNull { WhatsAppHandoffBuilder.sanitizePhoneNumber(it.phoneNumber) }.toMutableSet()
        val seenNameBirthdays = activeExisting.map { "${it.name.trim().lowercase()}|${it.birthdayMonth}-${it.birthdayDay}" }.toMutableSet()

        val candidates = mutableListOf<CsvImportCandidate>()
        var skipped = 0

        rows.drop(1).forEachIndexed { idx, row ->
            if (row.all { it.isBlank() }) return@forEachIndexed
            val name = cell(row, listOf("name", "full_name", "display_name", "contact")).take(120)
            if (name.isBlank()) {
                skipped++
                return@forEachIndexed
            }

            var month = cell(row, listOf("birthday_month", "month")).toIntOrNull()
            var day = cell(row, listOf("birthday_day", "day")).toIntOrNull()
            var year = cell(row, listOf("birth_year", "year")).toIntOrNull()

            if (month == null || day == null) {
                val dateStr = cell(row, listOf("birthday", "dob", "date_of_birth", "birth_date"))
                val parsed = tryParseDate(dateStr)
                if (parsed != null) {
                    month = parsed.first
                    day = parsed.second
                    if (year == null) year = parsed.third
                }
            }

            if (month == null || day == null || month !in 1..12 || day !in 1..BirthdayEngine.daysInMonth(month, 2024)) {
                skipped++
                return@forEachIndexed
            }

            val leapRes = LeapDayResolution.fromWireOrNull(cell(row, listOf("leap_day_resolution", "leap_day")))
            val needsLeapRepair = month == 2 && day == 29 && leapRes == null

            val phone = cell(row, listOf("phone", "phone_number", "mobile", "whatsapp"), isPhone = true)
                .take(20)
                .ifBlank { null }
            val email = cell(row, listOf("email", "email_address"))
                .take(254)
                .ifBlank { null }
            val relationship = RelationshipCategory.fromWire(cell(row, listOf("relationship", "relation", "category")))
            val closeness = RelationshipCloseness.fromWire(cell(row, listOf("closeness", "relationship_closeness")))
            val language = cell(row, listOf("language", "preferred_language")).take(10).ifBlank { "en" }
            val tone = MessageTone.fromWire(cell(row, listOf("preferred_tone", "tone")))
            val channel = DeliveryChannel.fromWire(cell(row, listOf("preferred_channel", "channel", "delivery_channel")))
            val facts = cell(row, listOf("important_facts", "facts"))
                .split("|", ";")
                .map { it.trim().take(200) }
                .filter { it.isNotEmpty() }
                .take(20)
            val notes = cell(row, listOf("notes", "note")).take(2000)
            val timezone = cell(row, listOf("timezone", "tz")).take(64).ifBlank { null }

            val normName = name.lowercase()
            val normPhone = WhatsAppHandoffBuilder.sanitizePhoneNumber(phone)
            val nameBdayKey = "$normName|$month-$day"
            val dupReason = when {
                normPhone != null && normPhone in seenPhones -> "Matches existing phone"
                nameBdayKey in seenNameBirthdays -> "Matches name & birthday"
                normName in seenNames -> "Matches existing name"
                else -> null
            }

            seenNames.add(normName)
            if (normPhone != null) seenPhones.add(normPhone)
            seenNameBirthdays.add(nameBdayKey)

            candidates.add(
                CsvImportCandidate(
                    rowNumber = idx + 2,
                    person = Person(
                        name = name,
                        birthdayMonth = month,
                        birthdayDay = day,
                        birthYear = year?.takeIf { it in 1900..2199 },
                        leapDayResolution = leapRes,
                        phoneNumber = phone,
                        email = email,
                        relationship = relationship,
                        relationshipCloseness = closeness,
                        preferredLanguage = language,
                        preferredTone = tone,
                        importantFacts = facts,
                        notes = notes,
                        preferredDeliveryChannel = channel,
                        timezone = timezone,
                    ),
                    duplicateReason = dupReason,
                    needsLeapDayRepair = needsLeapRepair,
                ),
            )
        }

        return CsvImportPreview(candidates = candidates, skippedRows = skipped)
    }

    private fun normalizeHeader(raw: String): String =
        raw.trim().removePrefix("\uFEFF").lowercase().replace(Regex("[\\s\\-]+"), "_")

    private fun tryParseDate(raw: String): Triple<Int, Int, Int?>? {
        if (raw.isBlank()) return null
        val cleaned = raw.trim()
        try {
            val iso = LocalDate.parse(cleaned)
            return Triple(iso.monthValue, iso.dayOfMonth, iso.year)
        } catch (_: Exception) {
            // Try MM-dd or yyyy-MM-dd variants
        }
        val mmDd = Regex("^--?(\\d{1,2})-(\\d{1,2})$").matchEntire(cleaned)
        if (mmDd != null) {
            val m = mmDd.groupValues[1].toIntOrNull()
            val d = mmDd.groupValues[2].toIntOrNull()
            if (m != null && d != null) return Triple(m, d, null)
        }
        val slash = Regex("^(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}))?$").matchEntire(cleaned)
        if (slash != null) {
            val m = slash.groupValues[1].toIntOrNull()
            val d = slash.groupValues[2].toIntOrNull()
            val y = slash.groupValues[3].toIntOrNull()
            if (m != null && d != null) return Triple(m, d, y)
        }
        return null
    }

    private fun parseRfc4180(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\r' -> {
                        // ignore CR in CRLF
                    }
                    else -> cell.append(c)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
