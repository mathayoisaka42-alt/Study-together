package com.example.security

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object PrivateVaultCrypto {
    private const val PBKDF2_ITERATIONS = 120_000
    private const val AES_KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12
    private const val SALT_BYTES = 16
    private const val KEY_CHECK_PLAINTEXT = "UNI_LINK_VAULT_VERIFIED_V1"

    data class EncryptedChunk(
        val ciphertextBase64: String,
        val ivBase64: String
    )

    data class VaultInitializationBundle(
        val vaultKey: SecretKey,
        val saltBase64: String,
        val keyCheckCiphertext: String,
        val keyCheckIv: String,
        val recoveryKeyFormatted: String,
        val recoverySaltBase64: String,
        val recoveryWrappedKey: String,
        val recoveryWrapIv: String
    )

    fun initializeVault(passphrase: String): VaultInitializationBundle {
        require(passphrase.length >= 6) { "Vault passphrase must be at least 6 characters." }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val vaultKey = deriveAesKey(passphrase, salt)

        val check = encryptText(KEY_CHECK_PLAINTEXT, vaultKey)

        // Generate a 24-character human-readable recovery key independent of Admin
        val rawRecovery = generateRecoveryCode()
        val recoverySalt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val recoveryWrappingKey = deriveAesKey(rawRecovery, recoverySalt)
        val wrapped = encryptBytes(vaultKey.encoded, recoveryWrappingKey)

        return VaultInitializationBundle(
            vaultKey = vaultKey,
            saltBase64 = Base64Codec.encode(salt),
            keyCheckCiphertext = check.ciphertextBase64,
            keyCheckIv = check.ivBase64,
            recoveryKeyFormatted = rawRecovery,
            recoverySaltBase64 = Base64Codec.encode(recoverySalt),
            recoveryWrappedKey = wrapped.ciphertextBase64,
            recoveryWrapIv = wrapped.ivBase64
        )
    }

    fun unlockWithPassphrase(
        passphrase: String,
        saltBase64: String,
        keyCheckCiphertext: String,
        keyCheckIv: String
    ): SecretKey? {
        if (passphrase.isEmpty()) return null
        return try {
            val salt = Base64Codec.decode(saltBase64)
            val candidate = deriveAesKey(passphrase, salt)
            val decrypted = decryptText(keyCheckCiphertext, keyCheckIv, candidate)
            if (decrypted == KEY_CHECK_PLAINTEXT) candidate else null
        } catch (_: Exception) {
            null
        }
    }

    fun unlockWithRecoveryKey(
        recoveryCode: String,
        recoverySaltBase64: String,
        recoveryWrappedKey: String,
        recoveryWrapIv: String,
        keyCheckCiphertext: String,
        keyCheckIv: String
    ): SecretKey? {
        val normalized = recoveryCode.trim().uppercase()
        if (normalized.isEmpty()) return null
        return try {
            val recoverySalt = Base64Codec.decode(recoverySaltBase64)
            val wrappingKey = deriveAesKey(normalized, recoverySalt)
            val rawVaultKeyBytes = decryptBytes(recoveryWrappedKey, recoveryWrapIv, wrappingKey)
            val vaultKey = SecretKeySpec(rawVaultKeyBytes, "AES")
            val check = decryptText(keyCheckCiphertext, keyCheckIv, vaultKey)
            if (check == KEY_CHECK_PLAINTEXT) vaultKey else null
        } catch (_: Exception) {
            null
        }
    }

    fun rewrapForNewPassphrase(
        existingVaultKey: SecretKey,
        newPassphrase: String,
        existingRecoverySaltBase64: String,
        existingRecoveryWrappedKey: String,
        existingRecoveryWrapIv: String
    ): VaultInitializationBundle {
        require(newPassphrase.length >= 6) { "Vault passphrase must be at least 6 characters." }
        val rng = SecureRandom()
        val newSalt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val derived = deriveAesKey(newPassphrase, newSalt)
        val check = encryptText(KEY_CHECK_PLAINTEXT, derived)
        return VaultInitializationBundle(
            vaultKey = derived,
            saltBase64 = Base64Codec.encode(newSalt),
            keyCheckCiphertext = check.ciphertextBase64,
            keyCheckIv = check.ivBase64,
            recoveryKeyFormatted = "",
            recoverySaltBase64 = existingRecoverySaltBase64,
            recoveryWrappedKey = existingRecoveryWrappedKey,
            recoveryWrapIv = existingRecoveryWrapIv
        )
    }

    fun encryptText(plaintext: String, key: SecretKey): EncryptedChunk {
        return encryptBytes(plaintext.toByteArray(Charsets.UTF_8), key)
    }

    fun decryptText(ciphertextBase64: String, ivBase64: String, key: SecretKey): String {
        val bytes = decryptBytes(ciphertextBase64, ivBase64, key)
        return String(bytes, Charsets.UTF_8)
    }

    fun encryptBytes(plainBytes: ByteArray, key: SecretKey): EncryptedChunk {
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainBytes)
        return EncryptedChunk(
            ciphertextBase64 = Base64Codec.encode(cipherBytes),
            ivBase64 = Base64Codec.encode(iv)
        )
    }

    fun decryptBytes(ciphertextBase64: String, ivBase64: String, key: SecretKey): ByteArray {
        val cipherBytes = Base64Codec.decode(ciphertextBase64)
        val iv = Base64Codec.decode(ivBase64)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }

    private fun deriveAesKey(secret: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, AES_KEY_BITS)
        return try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(raw, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun generateRecoveryCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        return (1..5).joinToString("-") {
            buildString(4) {
                repeat(4) { append(alphabet[rng.nextInt(alphabet.length)]) }
            }
        }
    }
}
