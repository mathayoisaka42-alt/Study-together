package com.example

import com.example.data.model.ContentSectionType
import com.example.data.model.MemberStatus
import com.example.security.InputValidators
import com.example.security.PasswordHasher
import com.example.security.PrivateVaultCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniLinkUnitTest {

    @Test
    fun passwordHasher_saltedPBKDF2_verifiesAndRejectsWrongPassword() {
        val hashed1 = PasswordHasher.hashPassword("UniLink@2026!")
        val hashed2 = PasswordHasher.hashPassword("UniLink@2026!")

        assertTrue(hashed1.saltBase64.isNotBlank())
        assertTrue(hashed1.hashBase64.isNotBlank())
        assertFalse(hashed1.hashBase64 == hashed2.hashBase64)

        assertTrue(PasswordHasher.verifyPassword("UniLink@2026!", hashed1.saltBase64, hashed1.hashBase64))
        assertFalse(PasswordHasher.verifyPassword("WrongPassword", hashed1.saltBase64, hashed1.hashBase64))
        assertFalse(PasswordHasher.verifyPassword("", hashed1.saltBase64, hashed1.hashBase64))

        val generated = PasswordHasher.generateSecureTemporaryPassword(12)
        assertEquals(12, generated.length)
    }

    @Test
    fun privateVaultCrypto_initializesEncryptsDecryptsAndRecovers() {
        val init = PrivateVaultCrypto.initializeVault("MySecretVaultKey#9")
        assertTrue(init.recoveryKeyFormatted.isNotBlank())
        assertTrue(init.saltBase64.isNotBlank())
        assertTrue(init.recoveryWrappedKey.isNotBlank())

        assertNull(
            PrivateVaultCrypto.unlockWithPassphrase(
                passphrase = "WrongPassphrase",
                saltBase64 = init.saltBase64,
                keyCheckCiphertext = init.keyCheckCiphertext,
                keyCheckIv = init.keyCheckIv
            )
        )

        val unlockedKey = PrivateVaultCrypto.unlockWithPassphrase(
            passphrase = "MySecretVaultKey#9",
            saltBase64 = init.saltBase64,
            keyCheckCiphertext = init.keyCheckCiphertext,
            keyCheckIv = init.keyCheckIv
        )
        assertNotNull(unlockedKey)

        val secretNote = "Private Physics Research Draft — Admin must never see this."
        val encText = PrivateVaultCrypto.encryptText(secretNote, unlockedKey!!)
        assertFalse(encText.ciphertextBase64.contains("Physics"))
        assertEquals(secretNote, PrivateVaultCrypto.decryptText(encText.ciphertextBase64, encText.ivBase64, unlockedKey))

        val secretFileBytes = byteArrayOf(10, 20, 30, 40, 50, 99, -12, 44)
        val encBytes = PrivateVaultCrypto.encryptBytes(secretFileBytes, unlockedKey)
        assertArrayEquals(secretFileBytes, PrivateVaultCrypto.decryptBytes(encBytes.ciphertextBase64, encBytes.ivBase64, unlockedKey))

        val recoveredKey = PrivateVaultCrypto.unlockWithRecoveryKey(
            recoveryCode = init.recoveryKeyFormatted,
            recoverySaltBase64 = init.recoverySaltBase64,
            recoveryWrappedKey = init.recoveryWrappedKey,
            recoveryWrapIv = init.recoveryWrapIv,
            keyCheckCiphertext = init.keyCheckCiphertext,
            keyCheckIv = init.keyCheckIv
        )
        assertNotNull(recoveredKey)
        assertEquals(secretNote, PrivateVaultCrypto.decryptText(encText.ciphertextBase64, encText.ivBase64, recoveredKey!!))
    }

    @Test
    fun inputValidators_andDomainEnums_enforceAllSystemRules() {
        assertEquals("james", InputValidators.normalizeUsername("  James "))
        assertTrue(InputValidators.isValidAdminUsername("james_01"))
        assertFalse(InputValidators.isValidAdminUsername("admin"))
        assertFalse(InputValidators.isValidAdminUsername("ab"))
        assertFalse(InputValidators.isValidAdminUsername("bad user!"))

        assertEquals("REG_2026_001", InputValidators.normalizeRegKey(" reg/2026 001 "))
        assertTrue(InputValidators.isValidRegNumber("CSC/2026/004"))
        assertTrue(InputValidators.isValidEmail("mathayoisaka42@gmail.com"))
        assertFalse(InputValidators.isValidEmail("not-an-email"))

        assertTrue(InputValidators.isAllowedMimeType("application/pdf"))
        assertTrue(InputValidators.isAllowedMimeType("image/png"))
        assertFalse(InputValidators.isAllowedMimeType("application/x-msdownload"))

        assertEquals(ContentSectionType.ASSIGNMENT, ContentSectionType.fromRaw("assignment"))
        assertEquals(MemberStatus.SUSPENDED, MemberStatus.fromRaw("suspended"))
    }
}
