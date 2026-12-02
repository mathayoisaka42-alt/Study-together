package com.example.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    data class HashedPassword(
        val saltBase64: String,
        val hashBase64: String
    )

    fun hashPassword(rawPassword: String): HashedPassword {
        require(rawPassword.length >= 6) { "Password must be at least 6 characters." }
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = pbkdf2(rawPassword.toCharArray(), salt)
        return HashedPassword(
            saltBase64 = Base64Codec.encode(salt),
            hashBase64 = Base64Codec.encode(hash)
        )
    }

    fun verifyPassword(rawPassword: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (rawPassword.isEmpty() || saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return try {
            val salt = Base64Codec.decode(saltBase64)
            val expected = Base64Codec.decode(expectedHashBase64)
            val actual = pbkdf2(rawPassword.toCharArray(), salt)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    fun generateSecureTemporaryPassword(length: Int = 10): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789!@#"
        val rng = SecureRandom()
        return buildString(length) {
            repeat(length) { append(chars[rng.nextInt(chars.length)]) }
        }
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
