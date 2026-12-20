package com.aistudio.birthdayautopilot.domain

enum class RelationshipCategory(val wire: String, val displayName: String) {
    FAMILY("family", "Family"),
    FRIEND("friend", "Friend"),
    COLLEAGUE("colleague", "Colleague"),
    PARTNER("partner", "Partner"),
    MENTOR("mentor", "Mentor"),
    OTHER("other", "Other");

    companion object {
        fun fromWire(value: String?): RelationshipCategory =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: FRIEND
    }
}

enum class RelationshipCloseness(val wire: String, val displayName: String) {
    CLOSE("close", "Close"),
    CASUAL("casual", "Casual"),
    DISTANT("distant", "Distant");

    companion object {
        fun fromWire(value: String?): RelationshipCloseness =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: CASUAL
    }
}

fun relationshipCardLabel(
    category: RelationshipCategory,
    closeness: RelationshipCloseness,
): String = if (category == RelationshipCategory.OTHER) {
    closeness.displayName
} else {
    category.displayName
}

enum class MessageTone(val wire: String, val displayName: String) {
    WARM("warm", "Warm"),
    FUNNY("funny", "Funny"),
    EMOTIONAL("emotional", "Emotional"),
    CASUAL("casual", "Casual"),
    PROFESSIONAL("professional", "Professional");

    companion object {
        fun fromWire(value: String?): MessageTone =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: WARM
    }
}

enum class MessageLength(val wire: String, val displayName: String) {
    SHORT("short", "Short"),
    STANDARD("standard", "Standard"),
    EXPANDED("expanded", "Expanded");

    companion object {
        fun fromWire(value: String?): MessageLength =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: STANDARD
    }
}

enum class LeapDayResolution(val wire: String, val displayName: String) {
    FEB28("feb28", "Celebrate Feb 28"),
    MAR1("mar1", "Celebrate Mar 1");

    companion object {
        fun fromWireOrNull(value: String?): LeapDayResolution? =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) }
    }
}

enum class DeliveryChannel(val wire: String, val displayName: String) {
    WHATSAPP("whatsapp", "WhatsApp"),
    SMS("sms", "SMS"),
    INSTAGRAM("instagram", "Instagram"),
    SNAPCHAT("snapchat", "Snapchat"),
    LINKEDIN("linkedin", "LinkedIn"),
    CLIPBOARD("clipboard", "Clipboard"),
    SHARE("share", "Share Sheet");

    companion object {
        fun fromWire(value: String?): DeliveryChannel =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: WHATSAPP
    }
}

enum class AutoSendPolicy(val wire: String, val displayName: String) {
    MANUAL_ONLY("manualOnly", "Manual confirmation"),
    AUTOMATIC_SMS_APPROVED("automaticSmsApproved", "Auto-SMS (unavailable in Play build)");

    companion object {
        fun fromWire(value: String?): AutoSendPolicy =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: MANUAL_ONLY
    }
}

enum class BirthdayStatus(val wire: String, val displayName: String) {
    CREATED("created", "Scheduled"),
    UPCOMING("upcoming", "Upcoming"),
    REMINDER_DUE("reminderDue", "Reminder due"),
    MESSAGE_NOT_PREPARED("messageNotPrepared", "Needs draft"),
    MESSAGE_DRAFTED("messageDrafted", "Drafted"),
    MESSAGE_REVIEWED("messageReviewed", "Reviewed"),
    READY_FOR_DELIVERY("readyForDelivery", "Ready"),
    HANDED_OFF("handedOff", "Handed off"),
    COMPLETED("completed", "Sent"),
    FAILED("failed", "Failed");

    companion object {
        fun fromWire(value: String?): BirthdayStatus =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: UPCOMING
    }
}

enum class DraftStatus(val wire: String, val displayName: String) {
    DRAFT("draft", "Draft"),
    READY("ready", "Ready"),
    APPROVED_FOR_AUTO_SMS("approvedForAutoSms", "Approved for Auto-SMS"),
    CONFIRMED_SENT("confirmedSent", "Confirmed Sent");

    companion object {
        fun fromWire(value: String?): DraftStatus =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: DRAFT
    }
}

enum class DeliveryOutcome(val wire: String, val displayName: String) {
    LAUNCHED("launched", "Launched"),
    COPIED("copied", "Copied"),
    LAUNCH_FAILED("launchFailed", "Launch Failed"),
    NOT_SENT("notSent", "Not Sent"),
    CONFIRMED("confirmed", "Sent");

    companion object {
        fun fromWire(value: String?): DeliveryOutcome =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: LAUNCHED
    }
}

enum class ProviderType(val wire: String, val displayName: String) {
    MANUAL("manual", "Manual"),
    FIREBASE_AI_LOGIC("firebase_ai_logic", "Gemini AI");

    companion object {
        fun fromWire(value: String?): ProviderType =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: MANUAL
    }
}

enum class ReminderKind(val wire: String, val daysBefore: Int, val label: String) {
    APPROACHING("approaching", 7, "7 days before"),
    PREPARE("prepare", 2, "2 days before"),
    READY("ready", 1, "1 day before"),
    BIRTHDAY("birthday", 0, "On birthday");

    companion object {
        fun fromWire(value: String?): ReminderKind =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: BIRTHDAY
    }
}
