package com.example.security

internal object Base64Codec {
    fun encode(bytes: ByteArray): String = try {
        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    } catch (_: RuntimeException) {
        java.util.Base64.getEncoder().encodeToString(bytes)
    }

    fun decode(encoded: String): ByteArray = try {
        android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP)
    } catch (_: RuntimeException) {
        java.util.Base64.getDecoder().decode(encoded)
    }
}
