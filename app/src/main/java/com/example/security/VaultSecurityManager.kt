package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class VaultUnlockMethod(val label: String) {
    BIOMETRIC("Fingerprint / Biometrics"),
    CUSTOM_PIN("Exclusive In-App Passcode");

    companion object {
        fun fromName(name: String?): VaultUnlockMethod =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BIOMETRIC
    }
}

/**
 * Pure Kotlin salted PBKDF2-HMAC-SHA256 passcode hasher and verifier.
 * Stores zero plaintext PINs anywhere on disk.
 */
object VaultPinHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 6
    const val MAX_FAILED_ATTEMPTS = 5
    const val COOLDOWN_MILLIS = 30_000L

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it.isDigit() }

    /**
     * Returns an encoded string in the format: `iterations$saltBase64$hashBase64`.
     */
    fun hashPin(pin: String): String {
        require(isValidPinFormat(pin)) { "PIN must be 4 to 6 digits" }
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = pbkdf2(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val hashB64 = Base64.getEncoder().encodeToString(hash)
        return "$ITERATIONS\$$saltB64\$$hashB64"
    }

    fun verifyPin(pin: String, encodedRecord: String?): Boolean {
        if (encodedRecord.isNullOrBlank() || !isValidPinFormat(pin)) return false
        val parts = encodedRecord.split("$")
        if (parts.size != 3) return false
        val iterations = parts[0].toIntOrNull()?.takeIf { it >= 10_000 } ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[1]) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val actualHash = pbkdf2(pin.toCharArray(), salt, iterations, expectedHash.size * 8)
        return MessageDigest.isEqual(expectedHash, actualHash)
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray, iterations: Int, keyBits: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, keyBits)
        return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
    }
}
