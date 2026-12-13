package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom

object PinSecurityHelper {

    private const val HASH_ROUNDS = 10_000

    fun normalizePinDigits(raw: String): String {
        return buildString {
            for (ch in raw.trim()) {
                when (ch) {
                    in '০'..'৯' -> append('0' + (ch - '০'))
                    in '0'..'9' -> append(ch)
                }
            }
        }
    }

    fun isValidPin(pin: String): Boolean {
        val normalized = normalizePinDigits(pin)
        return normalized.length == 4 && normalized.all { it in '0'..'9' }
    }

    fun generateSaltBase64(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytesToHex(bytes)
    }

    fun hashPinBase64(pin: String, saltHex: String): String {
        val normalized = normalizePinDigits(pin)
        val saltBytes = hexToBytes(saltHex)
        val pinBytes = normalized.toByteArray(Charsets.UTF_8)

        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(saltBytes)
        var current = digest.digest(pinBytes)
        repeat(HASH_ROUNDS - 1) {
            digest.reset()
            digest.update(saltBytes)
            current = digest.digest(current)
        }
        return bytesToHex(current)
    }

    fun verifyPin(inputPin: String, storedHashHex: String, storedSaltHex: String): Boolean {
        if (!isValidPin(inputPin) || storedHashHex.isBlank() || storedSaltHex.isBlank()) {
            return false
        }
        val candidateBytes = hexToBytes(hashPinBase64(inputPin, storedSaltHex))
        val expectedBytes = hexToBytes(storedHashHex)
        return MessageDigest.isEqual(candidateBytes, expectedBytes)
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(hexChars[v ushr 4])
            sb.append(hexChars[v and 0x0F])
        }
        return sb.toString()
    }

    private fun hexToBytes(hex: String): ByteArray {
        if (hex.length % 2 != 0) return ByteArray(0)
        return ByteArray(hex.length / 2) { idx ->
            val hi = hex[idx * 2].digitToIntOrNull(16) ?: 0
            val lo = hex[idx * 2 + 1].digitToIntOrNull(16) ?: 0
            ((hi shl 4) or lo).toByte()
        }
    }
}
