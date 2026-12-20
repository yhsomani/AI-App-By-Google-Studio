package com.aistudio.birthdayautopilot.data.model

import androidx.annotation.Keep
import com.aistudio.birthdayautopilot.domain.AutoSendPolicy
import com.aistudio.birthdayautopilot.domain.Birthday
import com.aistudio.birthdayautopilot.domain.BirthdayStatus
import com.aistudio.birthdayautopilot.domain.DeliveryChannel
import com.aistudio.birthdayautopilot.domain.DeliveryHandoff
import com.aistudio.birthdayautopilot.domain.DeliveryOutcome
import com.aistudio.birthdayautopilot.domain.DraftStatus
import com.aistudio.birthdayautopilot.domain.LeapDayResolution
import com.aistudio.birthdayautopilot.domain.MessageDraft
import com.aistudio.birthdayautopilot.domain.MessageLength
import com.aistudio.birthdayautopilot.domain.MessageTone
import com.aistudio.birthdayautopilot.domain.Person
import com.aistudio.birthdayautopilot.domain.ProviderType
import com.aistudio.birthdayautopilot.domain.QuietHours
import com.aistudio.birthdayautopilot.domain.RelationshipCategory
import com.aistudio.birthdayautopilot.domain.RelationshipCloseness
import com.aistudio.birthdayautopilot.domain.UserSettings
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val remindersEnabled: Boolean = true,
    val approachingEnabled: Boolean = true,
    val prepareEnabled: Boolean = true,
    val readyEnabled: Boolean = true,
    val birthdayEnabled: Boolean = true,
    val reminderHour: Long = 9L,
    val reminderMinute: Long = 0L,
    val quietHoursEnabled: Boolean = true,
    val quietStartMinutes: Long = 22L * 60L,
    val quietEndMinutes: Long = 8L * 60L,
    val deferToQuietEnd: Boolean = true,
    val userTimezone: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): UserSettings = UserSettings(
        remindersEnabled = remindersEnabled,
        approachingEnabled = approachingEnabled,
        prepareEnabled = prepareEnabled,
        readyEnabled = readyEnabled,
        birthdayEnabled = birthdayEnabled,
        reminderHour = reminderHour.toInt().coerceIn(0, 23),
        reminderMinute = reminderMinute.toInt().coerceIn(0, 59),
        quietHours = QuietHours(
            enabled = quietHoursEnabled,
            startMinutes = quietStartMinutes.toInt().coerceIn(0, 1439),
            endMinutes = quietEndMinutes.toInt().coerceIn(0, 1439),
            deferToEnd = deferToQuietEnd,
        ),
        userTimezone = userTimezone,
    )
}

fun UserSettings.toFirestoreCreateMap(uid: String): Map<String, Any> = buildMap {
    put("userId", uid)
    put("remindersEnabled", remindersEnabled)
    put("approachingEnabled", approachingEnabled)
    put("prepareEnabled", prepareEnabled)
    put("readyEnabled", readyEnabled)
    put("birthdayEnabled", birthdayEnabled)
    put("reminderHour", reminderHour.toLong())
    put("reminderMinute", reminderMinute.toLong())
    put("quietHoursEnabled", quietHours.enabled)
    put("quietStartMinutes", quietHours.startMinutes.toLong())
    put("quietEndMinutes", quietHours.endMinutes.toLong())
    put("deferToQuietEnd", quietHours.deferToEnd)
    userTimezone?.takeIf { it.isNotBlank() }?.let { put("userTimezone", it.take(64)) }
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
}

fun UserSettings.toFirestoreUpdateMap(): Map<String, Any> = buildMap {
    put("remindersEnabled", remindersEnabled)
    put("approachingEnabled", approachingEnabled)
    put("prepareEnabled", prepareEnabled)
    put("readyEnabled", readyEnabled)
    put("birthdayEnabled", birthdayEnabled)
    put("reminderHour", reminderHour.toLong())
    put("reminderMinute", reminderMinute.toLong())
    put("quietHoursEnabled", quietHours.enabled)
    put("quietStartMinutes", quietHours.startMinutes.toLong())
    put("quietEndMinutes", quietHours.endMinutes.toLong())
    put("deferToQuietEnd", quietHours.deferToEnd)
    userTimezone?.takeIf { it.isNotBlank() }?.let { put("userTimezone", it.take(64)) }
    put("updatedAt", FieldValue.serverTimestamp())
}

@Keep
@IgnoreExtraProperties
data class PersonDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val birthdayMonth: Long = 1L,
    val birthdayDay: Long = 1L,
    val birthYear: Long? = null,
    val leapDayResolution: String? = null,
    val phoneNumber: String? = null,
    val email: String? = null,
    val relationship: String = "friend",
    val relationshipCloseness: String = "casual",
    val preferredLanguage: String = "en",
    val preferredTone: String = "warm",
    val importantFacts: List<String> = emptyList(),
    val notes: String = "",
    val preferredDeliveryChannel: String = "whatsapp",
    val timezone: String? = null,
    val autoPrepare: Boolean = false,
    val autoSendPolicy: String = "manualOnly",
    val version: Long = 1L,
    val deletedAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): Person = Person(
        id = id,
        name = name,
        birthdayMonth = birthdayMonth.toInt().coerceIn(1, 12),
        birthdayDay = birthdayDay.toInt().coerceIn(1, 31),
        birthYear = birthYear?.toInt(),
        leapDayResolution = LeapDayResolution.fromWireOrNull(leapDayResolution),
        phoneNumber = phoneNumber,
        email = email,
        relationship = RelationshipCategory.fromWire(relationship),
        relationshipCloseness = RelationshipCloseness.fromWire(relationshipCloseness),
        preferredLanguage = preferredLanguage.ifBlank { "en" },
        preferredTone = MessageTone.fromWire(preferredTone),
        importantFacts = importantFacts,
        notes = notes,
        preferredDeliveryChannel = DeliveryChannel.fromWire(preferredDeliveryChannel),
        timezone = timezone,
        autoPrepare = autoPrepare,
        autoSendPolicy = AutoSendPolicy.fromWire(autoSendPolicy),
        version = version.toInt().coerceAtLeast(1),
        deletedAtMillis = deletedAtMillis,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L,
    )
}

fun Person.toFirestoreCreateMap(uid: String): Map<String, Any> = buildMap {
    put("userId", uid)
    put("name", name.trim().take(120))
    put("birthdayMonth", birthdayMonth.toLong())
    put("birthdayDay", birthdayDay.toLong())
    birthYear?.let { put("birthYear", it.toLong()) }
    leapDayResolution?.let { put("leapDayResolution", it.wire) }
    phoneNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { put("phoneNumber", it.take(20)) }
    email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(254)) }
    put("relationship", relationship.wire)
    put("relationshipCloseness", relationshipCloseness.wire)
    put("preferredLanguage", preferredLanguage.trim().ifBlank { "en" }.take(10))
    put("preferredTone", preferredTone.wire)
    put("importantFacts", importantFacts.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(20))
    put("notes", notes.take(2000))
    put("preferredDeliveryChannel", preferredDeliveryChannel.wire)
    timezone?.trim()?.takeIf { it.isNotEmpty() }?.let { put("timezone", it.take(64)) }
    put("autoPrepare", autoPrepare)
    put("autoSendPolicy", autoSendPolicy.wire)
    put("version", version.coerceAtLeast(1).toLong())
    deletedAtMillis?.let { put("deletedAtMillis", it.coerceAtLeast(0L)) }
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
}

fun Person.toFirestoreUpdateMap(nextVersion: Int): Map<String, Any> = buildMap {
    put("name", name.trim().take(120))
    put("birthdayMonth", birthdayMonth.toLong())
    put("birthdayDay", birthdayDay.toLong())
    if (birthYear != null) put("birthYear", birthYear.toLong()) else put("birthYear", FieldValue.delete())
    if (leapDayResolution != null) put("leapDayResolution", leapDayResolution.wire) else put("leapDayResolution", FieldValue.delete())
    val cleanPhone = phoneNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(20)
    if (cleanPhone != null) put("phoneNumber", cleanPhone) else put("phoneNumber", FieldValue.delete())
    val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(254)
    if (cleanEmail != null) put("email", cleanEmail) else put("email", FieldValue.delete())
    put("relationship", relationship.wire)
    put("relationshipCloseness", relationshipCloseness.wire)
    put("preferredLanguage", preferredLanguage.trim().ifBlank { "en" }.take(10))
    put("preferredTone", preferredTone.wire)
    put("importantFacts", importantFacts.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(20))
    put("notes", notes.take(2000))
    put("preferredDeliveryChannel", preferredDeliveryChannel.wire)
    val cleanTz = timezone?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
    if (cleanTz != null) put("timezone", cleanTz) else put("timezone", FieldValue.delete())
    put("autoPrepare", autoPrepare)
    put("autoSendPolicy", autoSendPolicy.wire)
    put("version", nextVersion.coerceAtLeast(1).toLong())
    if (deletedAtMillis != null) put("deletedAtMillis", deletedAtMillis.coerceAtLeast(0L)) else put("deletedAtMillis", FieldValue.delete())
    put("updatedAt", FieldValue.serverTimestamp())
}

@Keep
@IgnoreExtraProperties
data class BirthdayDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val personId: String = "",
    val cycleYear: Long = 2026L,
    val date: String = "",
    val status: String = "upcoming",
    val draftId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): Birthday = Birthday(
        id = id,
        personId = personId,
        cycleYear = cycleYear.toInt(),
        dateIso = date,
        status = BirthdayStatus.fromWire(status),
        draftId = draftId,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L,
    )
}

@Keep
@IgnoreExtraProperties
data class MessageDraftDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val birthdayId: String = "",
    val personId: String = "",
    val body: String = "",
    val tone: String = "warm",
    val length: String = "standard",
    val status: String = "draft",
    val providerType: String = "manual",
    val variationIndex: Long = 0L,
    val revision: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): MessageDraft = MessageDraft(
        id = id,
        birthdayId = birthdayId,
        personId = personId,
        body = body,
        tone = MessageTone.fromWire(tone),
        length = MessageLength.fromWire(length),
        status = DraftStatus.fromWire(status),
        providerType = ProviderType.fromWire(providerType),
        variationIndex = variationIndex.toInt().coerceAtLeast(0),
        revision = revision.toInt().coerceAtLeast(1),
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L,
    )
}

@Keep
@IgnoreExtraProperties
data class DeliveryHandoffDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val birthdayId: String = "",
    val draftId: String = "",
    val draftRevision: Long = 1L,
    val bodyHash: String = "",
    val channel: String = "whatsapp",
    val outcome: String = "launched",
    val atMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): DeliveryHandoff = DeliveryHandoff(
        id = id,
        birthdayId = birthdayId,
        draftId = draftId,
        draftRevision = draftRevision.toInt().coerceAtLeast(1),
        bodyHash = bodyHash,
        channel = DeliveryChannel.fromWire(channel),
        outcome = DeliveryOutcome.fromWire(outcome),
        atMillis = atMillis,
    )
}
