package com.purescan.app

import com.purescan.app.data.auth.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `hashPassword and verify validate correct password and reject wrong password`() {
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword("PureScan@2026", salt)

        assertEquals(64, hash.length)
        assertTrue(PasswordHasher.verify("PureScan@2026", salt, hash))
        assertFalse(PasswordHasher.verify("WrongPassword", salt, hash))
        assertFalse(PasswordHasher.verify("PureScan@2026", "different_salt", hash))
    }
}
