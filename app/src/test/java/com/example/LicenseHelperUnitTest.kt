package com.example

import com.example.crypto.ByteCodecs
import com.example.crypto.Ed25519
import com.example.crypto.LicenseHelper
import com.example.crypto.LicensePayload
import com.example.crypto.LicenseVerifyOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseHelperUnitTest {

    @Test
    fun `parses CashPointF wa_me license request URL`() {
        val url = "https://wa.me/261331602733?text=Salama%20tompoko%2C%20mangataka%20lakile%20lisansa%20CashPointF%20Cloud%20aho.%0A%E2%80%A2%20ID%20Kaonty%3A%20CPF-680729%0A%E2%80%A2%20Gmail%3A%20mgfanohery%40gmail.com%0A%E2%80%A2%20Faharetany%3A%201%20Volana%20(30%20andro)"
        val parsed = LicenseHelper.parseWhatsAppRequest(url)
        assertNotNull(parsed)
        assertEquals("CPF-680729", parsed!!.accountId)
        assertEquals("mgfanohery@gmail.com", parsed.email)
        assertEquals(30, parsed.durationDays)
        assertFalse(parsed.isLifetime)
    }

    @Test
    fun `parses lifetime WhatsApp request`() {
        val text = "Salama, ID Kaonty: CPF-999001, Gmail: test@gmail.com, Faharetany: Maharitra mandrakizay"
        val parsed = LicenseHelper.parseWhatsAppRequest(text)
        assertNotNull(parsed)
        assertEquals("CPF-999001", parsed!!.accountId)
        assertTrue(parsed.isLifetime)
        assertEquals(0, parsed.durationDays)
    }

    @Test
    fun `signs and verifies CPF1 license token with expiry and revocation checks`() {
        val kp = Ed25519.generateKeyPair()
        val pubB64 = ByteCodecs.encodeBase64Url(kp.publicKey32)
        val now = 1798000000L
        val payload = LicensePayload(
            version = "1.5",
            app = "CashPointF",
            accountId = "CPF-680729",
            email = "mgfanohery@gmail.com",
            issuedAtEpochSec = now,
            expiresAtEpochSec = now + (30 * 86400L),
            durationDays = 30,
            keyId = pubB64,
        )
        val token = LicenseHelper.signLicenseToken(payload, kp.seed32)
        assertTrue(token.startsWith("CPF1."))

        val valid = LicenseHelper.verifyLicenseToken(token, listOf("TestKey" to pubB64), nowEpochSec = now + 86400L)
        assertTrue(valid is LicenseVerifyOutcome.Valid)
        val v = valid as LicenseVerifyOutcome.Valid
        assertFalse(v.isExpired)
        assertFalse(v.isRevokedLocally)
        assertEquals(29L, v.daysRemaining)

        val revoked = LicenseHelper.verifyLicenseToken(
            token,
            listOf("TestKey" to pubB64),
            nowEpochSec = now + 86400L,
            revokedTokens = setOf(token),
        )
        assertTrue((revoked as LicenseVerifyOutcome.Valid).isRevokedLocally)

        val expired = LicenseHelper.verifyLicenseToken(token, listOf("TestKey" to pubB64), nowEpochSec = now + (31 * 86400L))
        assertTrue((expired as LicenseVerifyOutcome.Valid).isExpired)
    }

    @Test
    fun `signs and verifies Mandrakizay lifetime license never expires`() {
        val kp = Ed25519.generateKeyPair()
        val pubB64 = ByteCodecs.encodeBase64Url(kp.publicKey32)
        val now = 1798000000L
        val payload = LicensePayload(
            version = "1.5",
            app = "CashPointF",
            accountId = "CPF-111222",
            email = "vip@gmail.com",
            issuedAtEpochSec = now,
            expiresAtEpochSec = 0L,
            durationDays = 0,
            keyId = pubB64,
            isLifetime = true,
        )
        val token = LicenseHelper.signLicenseToken(payload, kp.seed32)
        // Verify 50 years in the future!
        val res = LicenseHelper.verifyLicenseToken(
            token,
            listOf("TestKey" to pubB64),
            nowEpochSec = now + (50L * 365L * 86400L),
        )
        assertTrue(res is LicenseVerifyOutcome.Valid)
        val v = res as LicenseVerifyOutcome.Valid
        assertTrue(v.isLifetime)
        assertFalse(v.isExpired)
        assertEquals("Mandrakizay", LicenseHelper.formatDate(v.payload.expiresAtEpochSec))
    }

    @Test
    fun `rejects Termux command pasted as license token with friendly Malagasy message`() {
        val res = LicenseHelper.verifyLicenseToken(
            rawToken = "pkg install -y nodejs\nmkdir -p ~/cpf-server",
            candidateKeys = emptyList(),
        )
        assertTrue(res is LicenseVerifyOutcome.Invalid)
        assertTrue((res as LicenseVerifyOutcome.Invalid).message.contains("CPF1."))
    }

    @Test
    fun `verifies both CPF1- dot and hyphen separated license tokens`() {
        val kp = Ed25519.generateKeyPair()
        val pubB64 = ByteCodecs.encodeBase64Url(kp.publicKey32)
        val now = 1798000000L
        val payload = LicensePayload(
            version = "1.5",
            app = "CashPointF",
            accountId = "CPF-680729",
            email = "mgfanohery@gmail.com",
            issuedAtEpochSec = now,
            expiresAtEpochSec = now + (30 * 86400L),
            durationDays = 30,
            keyId = pubB64,
        )
        val dotToken = LicenseHelper.signLicenseToken(payload, kp.seed32)
        val parts = dotToken.removePrefix("CPF1.").split('.')

        val hyphenDotToken = "CPF1-${parts[0]}.${parts[1]}"
        val hyphenOnlyToken = "CPF1-${parts[0]}-${parts[1]}"

        val res1 = LicenseHelper.verifyLicenseToken(hyphenDotToken, listOf("K" to pubB64), nowEpochSec = now + 100)
        val res2 = LicenseHelper.verifyLicenseToken(hyphenOnlyToken, listOf("K" to pubB64), nowEpochSec = now + 100)
        assertTrue(res1 is LicenseVerifyOutcome.Valid)
        assertTrue(res2 is LicenseVerifyOutcome.Valid)
        assertEquals("CPF-680729", (res1 as LicenseVerifyOutcome.Valid).payload.accountId)
        assertEquals("CPF-680729", (res2 as LicenseVerifyOutcome.Valid).payload.accountId)
    }
}
