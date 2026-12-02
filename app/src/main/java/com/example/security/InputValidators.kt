package com.example.security

import java.security.MessageDigest

object InputValidators {
    private val usernameRegex = Regex("^[a-z0-9_]{3,30}$")
    private val regKeySanitizeRegex = Regex("[^A-Z0-9_\\-]")
    private val emailRegex = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

    const val MAX_INLINE_FILE_BYTES = 620_000 // Safe margin under Firestore 1MB document limit after Base64

    val allowedMimePrefixes = listOf(
        "image/",
        "application/pdf",
        "text/",
        "application/msword",
        "application/vnd.openxmlformats-officedocument",
        "application/epub+zip"
    )

    fun normalizeUsername(raw: String): String = raw.trim().lowercase()

    fun isValidAdminUsername(raw: String): Boolean {
        val normalized = normalizeUsername(raw)
        if (!usernameRegex.matches(normalized)) return false
        val reserved = setOf("admin", "root", "system", "support", "unilink", "null", "undefined")
        return normalized !in reserved
    }

    fun normalizeRegKey(rawRegNumber: String): String =
        rawRegNumber.trim().uppercase().replace(regKeySanitizeRegex, "_")

    fun isValidRegNumber(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.length in 2..40 && normalizeRegKey(trimmed).length in 2..40
    }

    fun isValidEmail(raw: String): Boolean = emailRegex.matches(raw.trim().lowercase())

    fun isAllowedMimeType(mime: String?): Boolean {
        if (mime.isNullOrBlank()) return false
        val lower = mime.lowercase()
        return allowedMimePrefixes.any { lower.startsWith(it) }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
