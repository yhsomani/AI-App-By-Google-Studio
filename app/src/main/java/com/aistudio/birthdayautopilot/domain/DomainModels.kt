package com.aistudio.birthdayautopilot.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data class Person(
    val id: String = "",
    val name: String = "",
    val birthdayMonth: Int = 1,
    val birthdayDay: Int = 1,
    val birthYear: Int? = null,
    val leapDayResolution: LeapDayResolution? = null,
    val phoneNumber: String? = null,
    val email: String? = null,
    val relationship: RelationshipCategory = RelationshipCategory.FRIEND,
    val relationshipCloseness: RelationshipCloseness = RelationshipCloseness.CASUAL,
    val preferredLanguage: String = "en",
    val preferredTone: MessageTone = MessageTone.WARM,
    val importantFacts: List<String> = emptyList(),
    val notes: String = "",
    val preferredDeliveryChannel: DeliveryChannel = DeliveryChannel.WHATSAPP,
    val timezone: String? = null,
    val autoPrepare: Boolean = false,
    val autoSendPolicy: AutoSendPolicy = AutoSendPolicy.MANUAL_ONLY,
    val version: Int = 1,
    val deletedAtMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
) {
    val isLeapDay: Boolean get() = birthdayMonth == 2 && birthdayDay == 29
    val hasResolvableBirthday: Boolean get() = !isLeapDay || leapDayResolution != null
    val isDeleted: Boolean get() = deletedAtMillis != null
}

@Serializable
data class Birthday(
    val id: String = "",
    val personId: String = "",
    val cycleYear: Int = 2026,
    val dateIso: String = "",
    val status: BirthdayStatus = BirthdayStatus.UPCOMING,
    val draftId: String? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

@Serializable
data class MessageDraft(
    val id: String = "",
    val birthdayId: String = "",
    val personId: String = "",
    val body: String = "",
    val tone: MessageTone = MessageTone.WARM,
    val length: MessageLength = MessageLength.STANDARD,
    val status: DraftStatus = DraftStatus.DRAFT,
    val providerType: ProviderType = ProviderType.MANUAL,
    val variationIndex: Int = 0,
    val revision: Int = 1,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

@Serializable
data class DeliveryHandoff(
    val id: String = "",
    val birthdayId: String = "",
    val draftId: String = "",
    val draftRevision: Int = 1,
    val bodyHash: String = "",
    val channel: DeliveryChannel = DeliveryChannel.WHATSAPP,
    val outcome: DeliveryOutcome = DeliveryOutcome.LAUNCHED,
    val atMillis: Long = 0L,
)

@Serializable
data class QuietHours(
    val enabled: Boolean = true,
    val startMinutes: Int = 22 * 60,
    val endMinutes: Int = 8 * 60,
    val deferToEnd: Boolean = true,
) {
    fun containsMinute(minuteOfDay: Int): Boolean {
        if (!enabled || startMinutes == endMinutes) return false
        return if (startMinutes < endMinutes) {
            minuteOfDay in startMinutes until endMinutes
        } else {
            minuteOfDay >= startMinutes || minuteOfDay < endMinutes
        }
    }

    fun formattedWindow(): String = "${formatMinutes(startMinutes)} – ${formatMinutes(endMinutes)}"

    private fun formatMinutes(total: Int): String {
        val safe = ((total % 1440) + 1440) % 1440
        val h = safe / 60
        val m = safe % 60
        return "%02d:%02d".format(h, m)
    }
}

@Serializable
data class UserSettings(
    val remindersEnabled: Boolean = true,
    val approachingEnabled: Boolean = true,
    val prepareEnabled: Boolean = true,
    val readyEnabled: Boolean = true,
    val birthdayEnabled: Boolean = true,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val quietHours: QuietHours = QuietHours(),
    val userTimezone: String? = null,
) {
    fun isKindEnabled(kind: ReminderKind): Boolean = when (kind) {
        ReminderKind.APPROACHING -> approachingEnabled
        ReminderKind.PREPARE -> prepareEnabled
        ReminderKind.READY -> readyEnabled
        ReminderKind.BIRTHDAY -> birthdayEnabled
    }
}

data class NextBirthdayResult(
    val person: Person,
    val nextDate: LocalDate,
    val daysUntil: Int,
    val ageTurning: Int?,
    val cycleYear: Int,
    val birthdayId: String,
    val birthday: Birthday?,
    val draft: MessageDraft?,
    val latestHandoff: DeliveryHandoff?,
) {
    val isToday: Boolean get() = daysUntil == 0
    val isCompleted: Boolean get() = birthday?.status == BirthdayStatus.COMPLETED
    val isHandedOff: Boolean get() = birthday?.status == BirthdayStatus.HANDED_OFF
    val hasDraft: Boolean get() = draft != null && draft.body.isNotBlank()
}

data class ActivityEntry(
    val draft: MessageDraft,
    val person: Person?,
    val birthday: Birthday?,
    val latestHandoff: DeliveryHandoff?,
)
