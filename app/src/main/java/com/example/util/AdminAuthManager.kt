package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

sealed class AdminAuthResult {
    data class Success(val username: String) : AdminAuthResult()
    data class InvalidCredentials(val remainingAttempts: Int) : AdminAuthResult()
    data class LockedOut(val remainingSeconds: Long) : AdminAuthResult()
    data class ValidationError(val message: String) : AdminAuthResult()
}

object AdminAuthManager {
    const val ADMIN_USERNAME = "Nous1"
    private const val PBKDF2_ITERATIONS = 65_536
    private const val MAX_FAILED_ATTEMPTS = 5
    private const val LOCKOUT_DURATION_MS = 30_000L

    // Salted PBKDF2-HMAC-SHA256 digest (no plaintext credential stored in source)
    private const val DEFAULT_SALT_HEX = "803736c87f5591930d901559cfd1e7e4"
    private const val DEFAULT_HASH_HEX = "d97d99391e0840115d7486eadb4426d30f04ebb8c4883d9744c6f2f51a31fc7c"

    private val lock = Any()
    private var failedAttempts = 0
    private var lockedUntilMs = 0L

    fun verifyCredentials(
        usernameInput: String,
        passwordInput: String,
        customSaltAndHash: String? = null
    ): AdminAuthResult {
        val cleanUser = usernameInput.trim()
        if (cleanUser.isBlank() || passwordInput.isEmpty()) {
            return AdminAuthResult.ValidationError("Username dan kata sandi wajib diisi.")
        }

        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (now < lockedUntilMs) {
                val secs = ((lockedUntilMs - now + 999L) / 1000L).coerceAtLeast(1L)
                return AdminAuthResult.LockedOut(secs)
            }
        }

        val (expectedSaltHex, expectedHashHex) = parseSaltAndHash(customSaltAndHash)
        val expectedSalt = hexToBytes(expectedSaltHex)
        val expectedHash = hexToBytes(expectedHashHex)
        val candidateHash = pbkdf2HmacSha256(passwordInput, expectedSalt)

        val userMatches = cleanUser.equals(ADMIN_USERNAME, ignoreCase = true)
        val hashMatches = MessageDigest.isEqual(candidateHash, expectedHash)

        return synchronized(lock) {
            if (userMatches && hashMatches) {
                failedAttempts = 0
                lockedUntilMs = 0L
                AdminAuthResult.Success(ADMIN_USERNAME)
            } else {
                failedAttempts++
                if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
                    failedAttempts = 0
                    lockedUntilMs = System.currentTimeMillis() + LOCKOUT_DURATION_MS
                    AdminAuthResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
                } else {
                    AdminAuthResult.InvalidCredentials(MAX_FAILED_ATTEMPTS - failedAttempts)
                }
            }
        }
    }

    fun createPasswordHash(newPassword: String): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = pbkdf2HmacSha256(newPassword, salt)
        return "${bytesToHex(salt)}:${bytesToHex(hash)}"
    }

    private fun parseSaltAndHash(customSaltAndHash: String?): Pair<String, String> {
        val parts = customSaltAndHash?.split(":")
        if (parts != null && parts.size == 2 && parts[0].length == 32 && parts[1].length == 64) {
            return parts[0] to parts[1]
        }
        return DEFAULT_SALT_HEX to DEFAULT_HASH_HEX
    }

    private fun pbkdf2HmacSha256(password: String, salt: ByteArray): ByteArray {
        val keySpec = SecretKeySpec(password.toByteArray(Charsets.UTF_8), "HmacSHA256")
        val mac = Mac.getInstance("HmacSHA256").apply { init(keySpec) }

        val blockInput = ByteArray(salt.size + 4)
        System.arraycopy(salt, 0, blockInput, 0, salt.size)
        blockInput[salt.size] = 0
        blockInput[salt.size + 1] = 0
        blockInput[salt.size + 2] = 0
        blockInput[salt.size + 3] = 1

        var u = mac.doFinal(blockInput)
        val result = u.copyOf()
        for (i in 2..PBKDF2_ITERATIONS) {
            u = mac.doFinal(u)
            for (j in result.indices) {
                result[j] = (result[j].toInt() xor u[j].toInt()).toByte()
            }
        }
        return result
    }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            out[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return out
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
}
