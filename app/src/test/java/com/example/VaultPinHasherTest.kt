package com.example

import com.example.security.VaultPinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultPinHasherTest {

    @Test
    fun hashAndVerifyPin_acceptsMatching4To6DigitPins() {
        for (pin in listOf("1234", "09876", "246810")) {
            val encoded = VaultPinHasher.hashPin(pin)
            assertFalse(encoded.contains(pin))
            assertTrue(VaultPinHasher.verifyPin(pin, encoded))
            assertFalse(VaultPinHasher.verifyPin("0000", encoded))
        }
    }

    @Test
    fun isValidPinFormat_enforces4To6Digits() {
        assertFalse(VaultPinHasher.isValidPinFormat("123"))
        assertFalse(VaultPinHasher.isValidPinFormat("1234567"))
        assertFalse(VaultPinHasher.isValidPinFormat("12ab"))
        assertTrue(VaultPinHasher.isValidPinFormat("1234"))
        assertTrue(VaultPinHasher.isValidPinFormat("123456"))
    }
}
