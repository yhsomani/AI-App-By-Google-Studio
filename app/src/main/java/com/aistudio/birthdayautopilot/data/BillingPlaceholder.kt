package com.aistudio.birthdayautopilot.data

/**
 * Placeholder for Google Play Billing subscription verification.
 *
 * TODO: Integrate Play Billing Library (`com.android.billingclient:billing-ktx`)
 * and server-side purchase token verification before shipping paid tiers.
 * In this rewritten build, Gemini AI drafting is available via Firebase AI Logic
 * without requiring a Play Billing receipt.
 */
data class SubscriptionStatus(
    val planName: String = "Birthday Autopilot (Preview Access)",
    val billingAvailable: Boolean = false,
    val detail: String = "Play Billing receipt verification is not yet connected in this build. Reminder, tracking, and AI drafting features are unlocked for preview.",
)
