package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateLockTest {
    @Test
    fun `un schema valide est accepte`() {
        assertTrue(isValidPrivatePattern(listOf(0, 4, 8, 3)))
        assertFalse(isValidPrivatePattern(listOf(0, 4)))
        assertFalse(isValidPrivatePattern(listOf(0, 0, 4, 8)))
        assertFalse(isValidPrivatePattern(listOf(0, 4, 9)))
    }

    @Test
    fun `le schema est serialise et relu`() {
        assertEquals(listOf(0, 4, 8, 3), parsePattern(serializePattern(listOf(0, 4, 8, 3))!!))
        assertNull(serializePattern(listOf(0, 4)))
        assertNull(parsePattern("0,4,x"))
    }

    @Test
    fun `le code pin demande quatre chiffres au moins`() {
        assertTrue(isValidPrivatePin("1234"))
        assertFalse(isValidPrivatePin("123"))
        assertFalse(isValidPrivatePin("12a4"))
        assertFalse(isValidPrivatePin("123456789012345678901234567890123"))
    }

    @Test
    fun `le mot de passe demande quatre caracteres au moins`() {
        assertTrue(isValidPrivatePassword("abcd"))
        assertFalse(isValidPrivatePassword("abc"))
        assertFalse(isValidPrivatePassword("ab\tcd"))
    }

    @Test
    fun `l empreinte verifie le secret`() {
        val salt = privateLockSalt()
        val hash = privateLockHash("1234", salt)
        assertTrue(verifyPrivateLock("1234", salt, hash))
        assertFalse(verifyPrivateLock("4321", salt, hash))
        assertFalse(verifyPrivateLock("1234", salt, ""))
    }

    @Test
    fun `le sel change l empreinte`() {
        assertTrue(privateLockHash("1234", privateLockSalt()) != privateLockHash("1234", privateLockSalt()))
    }

    @Test
    fun `un type inconnu revient au telephone`() {
        assertEquals(PrivateLockType.DEVICE, parsePrivateLockType(null))
        assertEquals(PrivateLockType.DEVICE, parsePrivateLockType("inconnu"))
        assertEquals(PrivateLockType.PIN, parsePrivateLockType("PIN"))
    }
}
