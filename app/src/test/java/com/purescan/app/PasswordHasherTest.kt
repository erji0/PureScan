package com.purescan.app

import com.purescan.app.data.auth.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class PasswordHasherTest {

    @Test
    fun `generateSalt produces unique 32-char hex salts`() {
        val saltA = PasswordHasher.generateSalt()
        val saltB = PasswordHasher.generateSalt()

        assertEquals(32, saltA.length)
        assertEquals(32, saltB.length)
        assertNotEquals(saltA, saltB)
    }

    @Test
    fun `PBKDF2 hashPassword and verify validate correct password and reject wrong password`() {
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword("PureScan@2026", salt, iterations = 10_000)

        assertTrue(hash.startsWith("pbkdf2$10000$"))
        assertFalse(PasswordHasher.needsUpgrade(hash))
        assertTrue(PasswordHasher.verify("PureScan@2026", salt, hash))
        assertFalse(PasswordHasher.verify("WrongPassword", salt, hash))
        assertFalse(PasswordHasher.verify("PureScan@2026", "different_salt", hash))
    }

    @Test
    fun `verify remains backward compatible with legacy SHA-256 hash and flags upgrade`() {
        val salt = "abcdef0123456789abcdef0123456789"
        val legacyHash = MessageDigest.getInstance("SHA-256")
            .digest("$salt:123456".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        assertTrue(PasswordHasher.needsUpgrade(legacyHash))
        assertTrue(PasswordHasher.verify("123456", salt, legacyHash))
        assertFalse(PasswordHasher.verify("wrong", salt, legacyHash))
    }
}
