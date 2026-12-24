package com.example

import com.example.crypto.PinHashHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockUnitTest {

    @Test
    fun `validates 4-digit numeric PIN format`() {
        assertTrue(PinHashHelper.isValidPinFormat("2580"))
        assertTrue(PinHashHelper.isValidPinFormat("0000"))
        assertFalse(PinHashHelper.isValidPinFormat("123"))
        assertFalse(PinHashHelper.isValidPinFormat("12345"))
        assertFalse(PinHashHelper.isValidPinFormat("12a4"))
        assertFalse(PinHashHelper.isValidPinFormat(""))
    }

    @Test
    fun `hashes and verifies PIN with random salt and rejects wrong PIN`() {
        val salt = PinHashHelper.generateSalt()
        val hash = PinHashHelper.hashPin("4927", salt)

        val encoded = PinHashHelper.encodeRecord(salt, hash)
        val decoded = PinHashHelper.decodeRecord(encoded)
        assertNotNull(decoded)
        val (dSalt, dHash) = decoded!!

        assertTrue(PinHashHelper.verifyPin("4927", dSalt, dHash))
        assertFalse(PinHashHelper.verifyPin("4928", dSalt, dHash))
        assertFalse(PinHashHelper.verifyPin("0000", dSalt, dHash))
        assertFalse(PinHashHelper.verifyPin("abcd", dSalt, dHash))
    }

    @Test
    fun `same PIN with different salts produces different hashes`() {
        val salt1 = PinHashHelper.generateSalt()
        val salt2 = PinHashHelper.generateSalt()
        val hash1 = PinHashHelper.hashPin("1379", salt1)
        val hash2 = PinHashHelper.hashPin("1379", salt2)
        assertFalse(hash1.contentEquals(hash2))
    }
}
