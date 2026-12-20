package com.aistudio.birthdayautopilot.domain

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

object WhatsAppHandoffBuilder {
    fun sanitizePhoneNumber(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var digits = raw.filter { it.isDigit() }
        if (digits.startsWith("00")) {
            digits = digits.drop(2)
        }
        if (digits.length !in 7..15) return null
        if (digits.startsWith("0")) return null
        return digits
    }

    fun buildWhatsAppUrl(phoneNumber: String?, messageBody: String): String? {
        val sanitized = sanitizePhoneNumber(phoneNumber) ?: return null
        val encoded = URLEncoder.encode(messageBody.trim(), StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "https://wa.me/$sanitized?text=$encoded"
    }

    fun bodyHashSha256(messageBody: String): String {
        val normalized = messageBody.trim()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
