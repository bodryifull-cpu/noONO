package com.noono.app.data.app.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты для [PinHasher] — PBKDF2-хэширование PIN.
 */
class PinHasherTest {

    @Test
    fun `verify accepts correct pin`() {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.toHex(PinHasher.hash("1234", salt, 100_000))
        assertTrue(PinHasher.verify("1234", PinHasher.toHex(salt), hash, 100_000))
    }

    @Test
    fun `verify rejects wrong pin`() {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.toHex(PinHasher.hash("1234", salt, 100_000))
        assertFalse(PinHasher.verify("9999", PinHasher.toHex(salt), hash, 100_000))
    }

    @Test
    fun `different salts produce different hashes for same pin`() {
        val salt1 = PinHasher.generateSalt()
        val salt2 = PinHasher.generateSalt()
        val h1 = PinHasher.hash("1234", salt1, 100_000)
        val h2 = PinHasher.hash("1234", salt2, 100_000)
        assertFalse(h1.contentEquals(h2))
    }

    @Test
    fun `hex round-trip`() {
        val bytes = byteArrayOf(0x00, 0x0F, 0x10, 0x7F, -1) // -1 == 0xFF
        val hex = PinHasher.toHex(bytes)
        assertEquals("000f107fff", hex)
        assertTrue(PinHasher.hexToBytes(hex).contentEquals(bytes))
    }

    @Test
    fun `hash is deterministic for same input`() {
        val salt = PinHasher.hexToBytes("00112233445566778899aabbccddeeff")
        val h1 = PinHasher.hash("4321", salt, 10_000)
        val h2 = PinHasher.hash("4321", salt, 10_000)
        assertTrue(h1.contentEquals(h2))
        // PBKDF2-HMAC-SHA256 с 256-битным выходом → 64 hex-символа.
        assertEquals(64, PinHasher.toHex(h1).length)
    }

    @Test
    fun `hash length differs from input`() {
        // sanity: хэш не равен «самому PIN»
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.toHex(PinHasher.hash("1234", salt, 100_000))
        assertNotEquals("1234", hash)
    }
}
