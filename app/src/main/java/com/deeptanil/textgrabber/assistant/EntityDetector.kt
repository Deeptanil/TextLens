package com.deeptanil.textgrabber.assistant

import android.util.Patterns

sealed class DetectedEntity(val value: String, val actionLabel: String) {
    class Url(value: String) : DetectedEntity(value, "OPEN")
    class Email(value: String) : DetectedEntity(value, "MAIL")
    class Phone(value: String) : DetectedEntity(value, "CALL")
}

object EntityDetector {

    private val PHONE_REGEX = Regex("""(?<!\d)(?:\+?\d[\d\s\-().]{6,16}\d)(?!\d)""")

    fun detect(rawText: String): DetectedEntity? {
        val text = rawText.trim()
        if (text.isEmpty() || text.length > 500) return null

        val emailMatch = Patterns.EMAIL_ADDRESS.matcher(text)
        if (emailMatch.find()) {
            val email = emailMatch.group()
            if (!email.isNullOrBlank()) return DetectedEntity.Email(email)
        }

        val urlMatch = Patterns.WEB_URL.matcher(text)
        if (urlMatch.find()) {
            val rawUrl = urlMatch.group()
            if (!rawUrl.isNullOrBlank()) {
                val normalized = if (rawUrl.startsWith("http://", ignoreCase = true) ||
                    rawUrl.startsWith("https://", ignoreCase = true)
                ) {
                    rawUrl
                } else {
                    "https://$rawUrl"
                }
                return DetectedEntity.Url(normalized)
            }
        }

        val phoneMatch = PHONE_REGEX.find(text)
        if (phoneMatch != null) {
            val digits = phoneMatch.value.filter { it.isDigit() || it == '+' }
            if (digits.count { it.isDigit() } in 7..15) {
                return DetectedEntity.Phone(digits)
            }
        }

        return null
    }
}
