package com.aistudio.birthdayautopilot.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

@Serializable
data class DataExportEnvelope(
    val schemaVersion: Int = 1,
    val exportedAt: String,
    val app: String = "Birthday Autopilot",
    val people: List<Person>,
    val birthdays: List<Birthday>,
    val drafts: List<MessageDraft>,
    val deliveryHandoffs: List<DeliveryHandoff>,
    val settings: UserSettings,
)

object DataExportBuilder {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun buildJsonExport(
        people: List<Person>,
        birthdays: List<Birthday>,
        drafts: List<MessageDraft>,
        handoffs: List<DeliveryHandoff>,
        settings: UserSettings,
    ): String {
        val envelope = DataExportEnvelope(
            exportedAt = Instant.now().toString(),
            people = people.filter { !it.isDeleted },
            birthdays = birthdays,
            drafts = drafts,
            deliveryHandoffs = handoffs,
            settings = settings,
        )
        return json.encodeToString(envelope)
    }
}
