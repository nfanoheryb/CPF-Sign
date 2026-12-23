package com.example

import com.example.crypto.ByteCodecs
import com.example.crypto.CryptoEngine
import com.example.crypto.Ed25519
import com.example.crypto.EnvelopeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoEngineUnitTest {

    @Test
    fun `pinned CashPointF key decodes cleanly to 32 bytes`() {
        val inspection = CryptoEngine.inspectKey(CryptoEngine.PINNED_DEFAULT_KEY_ID)
        assertTrue(inspection.isValidBase64Url)
        assertEquals(32, inspection.decodedByteLength)
        assertEquals("7FdldnjVKDQt7JwzEeKQE1E5zrdK5iN8WZuggtQLfdo", inspection.rawString)
    }

    @Test
    fun `Ed25519 matches RFC 8032 test vector 1 (empty message)`() {
        val seed = ByteCodecs.decodeHex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")
        val expectedPub = "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a"
        val expectedSig =
            "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155" +
                "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b"

        val pub = Ed25519.derivePublicKey(seed)
        assertEquals(expectedPub, ByteCodecs.encodeHex(pub))

        val msg = ByteArray(0)
        val sig = Ed25519.sign(msg, seed)
        assertEquals(expectedSig, ByteCodecs.encodeHex(sig))
        assertTrue(Ed25519.verify(msg, sig, pub))

        // Tampered message must fail
        assertFalse(Ed25519.verify("x".toByteArray(), sig, pub))
    }

    @Test
    fun `Ed25519 matches RFC 8032 test vector 2 (1-byte message 0x72)`() {
        val seed = ByteCodecs.decodeHex("4ccd089b28ff96da9db6c346ec114e0f5b8a319f35aba624da8cf6ed4fb8a6fb")
        val expectedPub = "3d4017c3e843895a92b70aa74d1b7ebc9c982ccf2ec4968cc0cd55f12af4660c"
        val expectedSig =
            "92a009a9f0d4cab8720e820b5f642540a2b27b5416503f8fb3762223ebdb69da" +
                "085ac1e43e15996e458f3613d0f11d8c387b2eaeb4302aeeb00d291612bb0c00"

        val pub = Ed25519.derivePublicKey(seed)
        assertEquals(expectedPub, ByteCodecs.encodeHex(pub))

        val msg = ByteCodecs.decodeHex("72")
        val sig = Ed25519.sign(msg, seed)
        assertEquals(expectedSig, ByteCodecs.encodeHex(sig))
        assertTrue(Ed25519.verify(msg, sig, pub))

        // Tampered signature byte must fail
        val badSig = sig.copyOf()
        badSig[0] = (badSig[0].toInt() xor 0x01).toByte()
        assertFalse(Ed25519.verify(msg, badSig, pub))
    }

    @Test
    fun `Ed25519 matches RFC 8032 test vector 3 (2-byte message 0xaf82)`() {
        val seed = ByteCodecs.decodeHex("c5aa8df43f9f837bedb7442f31dcb7b166d38535076f094b85ce3a2e0b4458f7")
        val expectedPub = "fc51cd8e6218a1a38da47ed00230f0580816ed13ba3303ac5deb911548908025"
        val expectedSig =
            "6291d657deec24024827e69c3abe01a30ce548a284743a445e3680d7db5ac3ac" +
                "18ff9b538d16f290ae67f760984dc6594a7c15e9716ed28dc027beceea1ec40a"

        val pub = Ed25519.derivePublicKey(seed)
        assertEquals(expectedPub, ByteCodecs.encodeHex(pub))

        val msg = ByteCodecs.decodeHex("af82")
        val sig = Ed25519.sign(msg, seed)
        assertEquals(expectedSig, ByteCodecs.encodeHex(sig))
        assertTrue(Ed25519.verify(msg, sig, pub))
    }

    @Test
    fun `HMAC-SHA256 signs and verifies with tamper detection`() {
        val msg = """{"amount":50000,"currency":"MGA"}""".toByteArray(Charsets.UTF_8)
        val secret = "test-only-unit-secret"
        val sig = CryptoEngine.signHmacSha256(msg, secret)
        assertEquals(32, sig.size)
        assertTrue(CryptoEngine.verifyHmacSha256(msg, sig, secret))
        assertFalse(CryptoEngine.verifyHmacSha256(msg, sig, "wrong-secret"))
    }

    @Test
    fun `canonicalizeJson sorts keys deterministically`() {
        val input = """{ "z": 1, "a": { "d": true, "b": "hi" } }"""
        assertEquals("""{"a":{"b":"hi","d":true},"z":1}""", ByteCodecs.canonicalizeJson(input))
    }

    @Test
    fun `buildSigningInput formats Cloud v1_5 canonical envelope`() {
        val body = """{"ok":true}"""
        val expectedHash = ByteCodecs.sha256Hex(body)
        val canonical = CryptoEngine.buildSigningInputPreview(
            payload = body,
            mode = EnvelopeMode.CLOUD_V15_CANONICAL,
            timestamp = "1700000000",
            method = "post",
            path = "/v1.5/verify",
        )
        assertEquals("POST\n/v1.5/verify\n1700000000\n$expectedHash", canonical)
    }

    @Test
    fun `Base64url round-trip handles arbitrary bytes without padding`() {
        val sample = byteArrayOf(0, 1, 2, -1, -2, 63, 62, 127, -128)
        val b64u = ByteCodecs.encodeBase64Url(sample)
        assertFalse(b64u.contains("="))
        assertEquals(ByteCodecs.encodeHex(sample), ByteCodecs.encodeHex(ByteCodecs.decodeBase64Flexible(b64u)))
    }
}
