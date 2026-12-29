package com.example.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class HashedSecret(
    val hashBase64: String,
    val saltBase64: String,
)

/**
 * Cryptographic manager for Wallet Lock credentials (Password & 3x3 Pattern).
 * Uses PBKDF2-HMAC-SHA256 with random 128-bit salt and constant-time comparison.
 * Never persists plaintext passwords or patterns.
 */
object WalletLockManager {
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    const val MIN_PASSWORD_LENGTH = 6
    const val MIN_PATTERN_DOTS = 4

    private val secureRandom = SecureRandom()

    fun validatePasswordStrength(password: String): Result<String> = runCatching {
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "Password minimal $MIN_PASSWORD_LENGTH karakter."
        }
        require(password.any { !it.isWhitespace() }) {
            "Password tidak boleh hanya berisi spasi."
        }
        password
    }

    fun validatePattern(patternDots: List<Int>): Result<String> = runCatching {
        val unique = patternDots.distinct()
        require(unique.size >= MIN_PATTERN_DOTS) {
            "Pola minimal menghubungkan $MIN_PATTERN_DOTS titik."
        }
        require(unique.all { it in 0..8 }) {
            "Indeks titik pola tidak valid."
        }
        encodePattern(unique)
    }

    fun encodePattern(patternDots: List<Int>): String =
        patternDots.joinToString(separator = "-")

    fun hashSecret(secret: String): HashedSecret {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val hash = pbkdf2(secret, salt)
        return HashedSecret(
            hashBase64 = Base64.getEncoder().encodeToString(hash),
            saltBase64 = Base64.getEncoder().encodeToString(salt),
        ).also {
            hash.fill(0)
            salt.fill(0)
        }
    }

    fun verifySecret(
        candidate: String,
        expectedHashBase64: String,
        saltBase64: String,
    ): Boolean {
        if (candidate.isEmpty() || expectedHashBase64.isBlank() || saltBase64.isBlank()) return false
        return runCatching {
            val expectedHash = Base64.getDecoder().decode(expectedHashBase64)
            val salt = Base64.getDecoder().decode(saltBase64)
            if (salt.size < SALT_BYTES || expectedHash.size < 32) {
                expectedHash.fill(0)
                salt.fill(0)
                return false
            }
            val candidateHash = pbkdf2(candidate, salt)
            val match = MessageDigest.isEqual(candidateHash, expectedHash)
            candidateHash.fill(0)
            expectedHash.fill(0)
            salt.fill(0)
            match
        }.getOrDefault(false)
    }

    private fun pbkdf2(secret: String, salt: ByteArray): ByteArray {
        val chars = secret.toCharArray()
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            skf.generateSecret(spec).encoded
        } finally {
            chars.fill('\u0000')
            spec.clearPassword()
        }
    }
}
