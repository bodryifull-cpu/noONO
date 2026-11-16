package com.noono.app.data.app.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PBKDF2-HMAC-SHA256 для PIN-кода.
 *
 *  - соль: 16 байт из [SecureRandom], хранится рядом с хэшем (соль — не секрет);
 *  - 100 000 итераций (см. [com.noono.app.data.app.entity.SettingsEntity.pinIterations]);
 *  - сравнение — constant-time ([MessageDigest.isEqual]), чтобы не утекал тайминг.
 *
 * Тот же KDF позже даст ключ для SQLCipher (release-сборка).
 */
object PinHasher {

    fun generateSalt(): ByteArray = ByteArray(16).also(SecureRandom()::nextBytes)

    fun hash(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword() // пароль не задерживается в памяти дольше нужного
        }
    }

    /** Constant-time сверка PIN с сохранённым хэшем. */
    fun verify(pin: String, saltHex: String, expectedHashHex: String, iterations: Int): Boolean {
        val salt = hexToBytes(saltHex)
        val expected = hexToBytes(expectedHashHex)
        val actual = hash(pin, salt, iterations)
        return MessageDigest.isEqual(actual, expected)
    }

    fun toHex(bytes: ByteArray): String {
        val chars = CharArray(bytes.size * 2)
        val hex = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Hex string must have even length" }
        return ByteArray(hex.length / 2) { i ->
            ((hexDigit(hex[i * 2]) shl 4) or hexDigit(hex[i * 2 + 1])).toByte()
        }
    }

    private fun hexDigit(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> throw IllegalArgumentException("Not a hex digit: $c")
    }
}
