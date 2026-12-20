package com.aistudio.birthdayautopilot.data

import android.content.Context
import android.provider.ContactsContract
import com.aistudio.birthdayautopilot.domain.BirthdayEngine
import com.aistudio.birthdayautopilot.domain.CsvImportCandidate
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.WhatsAppHandoffBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

object DeviceContactsReader {
    suspend fun readBirthdays(
        context: Context,
        existingPeople: List<Person>,
    ): List<CsvImportCandidate> = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val active = existingPeople.filter { !it.isDeleted }
        val seenNames = active.map { it.name.trim().lowercase() }.toMutableSet()
        val seenPhones = active.mapNotNull { WhatsAppHandoffBuilder.sanitizePhoneNumber(it.phoneNumber) }.toMutableSet()

        val projection = arrayOf(
            ContactsContract.Data.CONTACT_ID,
            ContactsContract.Data.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Event.START_DATE,
        )
        val selection = "${ContactsContract.Data.MIMETYPE}=? AND ${ContactsContract.CommonDataKinds.Event.TYPE}=?"
        val args = arrayOf(
            ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY.toString(),
        )

        val candidates = mutableListOf<CsvImportCandidate>()
        try {
            cr.query(ContactsContract.Data.CONTENT_URI, projection, selection, args, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DISPLAY_NAME)
                val dateIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Event.START_DATE)
                var row = 1
                while (cursor.moveToNext()) {
                    val contactId = cursor.getString(idIdx) ?: continue
                    val name = cursor.getString(nameIdx)?.trim()?.take(120) ?: continue
                    val rawDate = cursor.getString(dateIdx)?.trim() ?: continue
                    val parsed = parseAndroidBirthday(rawDate) ?: continue
                    val (month, day, year) = parsed
                    if (month !in 1..12 || day !in 1..BirthdayEngine.daysInMonth(month, 2024)) continue

                    val phone = queryPrimaryPhone(context, contactId)
                    val email = queryPrimaryEmail(context, contactId)
                    val normPhone = WhatsAppHandoffBuilder.sanitizePhoneNumber(phone)
                    val normName = name.lowercase()
                    val dupReason = when {
                        normPhone != null && normPhone in seenPhones -> "Matches existing phone"
                        normName in seenNames -> "Matches existing name"
                        else -> null
                    }
                    seenNames.add(normName)
                    if (normPhone != null) seenPhones.add(normPhone)

                    candidates.add(
                        CsvImportCandidate(
                            rowNumber = row++,
                            person = Person(
                                name = name,
                                birthdayMonth = month,
                                birthdayDay = day,
                                birthYear = year?.takeIf { it in 1900..2199 },
                                phoneNumber = phone?.take(20),
                                email = email?.take(254),
                            ),
                            duplicateReason = dupReason,
                            needsLeapDayRepair = month == 2 && day == 29,
                        ),
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }
        candidates.sortedBy { it.person.name.lowercase() }
    }

    private fun queryPrimaryPhone(context: Context, contactId: String): String? = try {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID}=?",
            arrayOf(contactId),
            null,
        )?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.trim()?.ifBlank { null } else null
        }
    } catch (_: SecurityException) {
        null
    }

    private fun queryPrimaryEmail(context: Context, contactId: String): String? = try {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Email.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
            "${ContactsContract.CommonDataKinds.Email.CONTACT_ID}=?",
            arrayOf(contactId),
            null,
        )?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.trim()?.ifBlank { null } else null
        }
    } catch (_: SecurityException) {
        null
    }

    private fun parseAndroidBirthday(raw: String): Triple<Int, Int, Int?>? {
        try {
            val d = LocalDate.parse(raw)
            return Triple(d.monthValue, d.dayOfMonth, d.year)
        } catch (_: Exception) {
            // Try yearless formats like --MM-dd or MM-dd
        }
        val mmDd = Regex("^--?(\\d{1,2})-(\\d{1,2})$").matchEntire(raw)
        if (mmDd != null) {
            val m = mmDd.groupValues[1].toIntOrNull()
            val d = mmDd.groupValues[2].toIntOrNull()
            if (m != null && d != null) return Triple(m, d, null)
        }
        val ymd = Regex("^(\\d{4})/(\\d{1,2})/(\\d{1,2})$").matchEntire(raw)
        if (ymd != null) {
            val y = ymd.groupValues[1].toIntOrNull()
            val m = ymd.groupValues[2].toIntOrNull()
            val d = ymd.groupValues[3].toIntOrNull()
            if (y != null && m != null && d != null) return Triple(m, d, y)
        }
        return null
    }
}
