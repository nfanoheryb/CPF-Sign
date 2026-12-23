package com.example.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class CryptoAlgorithm(
    val displayName: String,
    val headerValue: String,
    val shortBadge: String,
) {
    ED25519("Ed25519", "Ed25519", "ED25519"),
    ECDSA_P256("ECDSA P-256", "ES256", "ES256"),
    HMAC_SHA256("HMAC-SHA256", "HS256", "HS256"),
}

enum class ByteEncoding(val label: String) {
    BASE64URL("Base64url"),
    BASE64("Base64"),
    HEX("Hex"),
}

enum class EnvelopeMode(val label: String, val description: String) {
    RAW("Raw Body", "Soniavina mivantana ny payload"),
    TIMESTAMP_DOT_BODY("ts.body", "Format: <timestamp>.<payload>"),
    CLOUD_V15_CANONICAL("Cloud v1.5", "METHOD\\nPATH\\nTS\\nSHA256(body)"),
}

data class KeyInspection(
    val rawString: String,
    val decodedByteLength: Int?,
    val hexPreview: String,
    val sha256Fingerprint: String,
    val detectedType: String,
    val isValidBase64Url: Boolean,
)

/**
 * Unified cryptographic engine for Ed25519, Hardware-backed ECDSA P-256, and HMAC-SHA256.
 */
object CryptoEngine {

    const val PINNED_DEFAULT_KEY_ID = "7FdldnjVKDQt7JwzEeKQE1E5zrdK5iN8WZuggtQLfdo"
    const val PINNED_KEY_LABEL = "CashPointF Cloud v1.5 (Pinned)"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    fun inspectKey(rawKey: String): KeyInspection {
        val trimmed = rawKey.trim()
        val utf8Sha = ByteCodecs.shortFingerprint(trimmed.toByteArray(Charsets.UTF_8))
        return try {
            val decoded = ByteCodecs.decodeBase64Flexible(trimmed)
            val detected = when (decoded.size) {
                32 -> "32 bytes (Ed25519 pub / 256-bit key)"
                64 -> "64 bytes (Ed25519 sig / secret)"
                65 -> "65 bytes (EC P-256 uncompressed)"
                else -> if (decoded.size > 80) "${decoded.size} bytes (DER / SPKI key)" else "${decoded.size} bytes"
            }
            KeyInspection(
                rawString = trimmed,
                decodedByteLength = decoded.size,
                hexPreview = ByteCodecs.encodeHex(decoded).uppercase(),
                sha256Fingerprint = ByteCodecs.shortFingerprint(decoded),
                detectedType = detected,
                isValidBase64Url = true,
            )
        } catch (_: Exception) {
            KeyInspection(
                rawString = trimmed,
                decodedByteLength = null,
                hexPreview = ByteCodecs.encodeHex(trimmed.toByteArray(Charsets.UTF_8)).uppercase(),
                sha256Fingerprint = utf8Sha,
                detectedType = "Key ID / UTF-8 token (${trimmed.length} chars)",
                isValidBase64Url = false,
            )
        }
    }

    fun buildSigningInput(
        payload: String,
        mode: EnvelopeMode,
        timestamp: String,
        method: String = "POST",
        path: String = "/v1.5/verify",
    ): ByteArray {
        val text = when (mode) {
            EnvelopeMode.RAW -> payload
            EnvelopeMode.TIMESTAMP_DOT_BODY -> "$timestamp.$payload"
            EnvelopeMode.CLOUD_V15_CANONICAL -> {
                val bodyHash = ByteCodecs.sha256Hex(payload)
                "${method.uppercase()}\n$path\n$timestamp\n$bodyHash"
            }
        }
        return text.toByteArray(Charsets.UTF_8)
    }

    fun buildSigningInputPreview(
        payload: String,
        mode: EnvelopeMode,
        timestamp: String,
        method: String = "POST",
        path: String = "/v1.5/verify",
    ): String = String(buildSigningInput(payload, mode, timestamp, method, path), Charsets.UTF_8)

    fun signEd25519(message: ByteArray, seedBytes: ByteArray): ByteArray =
        Ed25519.sign(message, seedBytes)

    fun verifyEd25519(message: ByteArray, signatureBytes: ByteArray, publicKeyBytes: ByteArray): Boolean =
        Ed25519.verify(message, signatureBytes, publicKeyBytes)

    fun signHmacSha256(message: ByteArray, secret: String): ByteArray {
        require(secret.isNotEmpty()) { "Ampidiro ny HMAC secret aloha" }
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(message)
    }

    fun verifyHmacSha256(message: ByteArray, expectedSig: ByteArray, secret: String): Boolean {
        if (secret.isEmpty() || expectedSig.isEmpty()) return false
        val computed = signHmacSha256(message, secret)
        return ByteCodecs.constantTimeEquals(computed, expectedSig)
    }

    fun verifyEcdsaP256(message: ByteArray, signatureBytes: ByteArray, publicKeyDer: ByteArray): Boolean {
        val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(publicKeyDer))
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(pubKey)
        verifier.update(message)
        return verifier.verify(signatureBytes)
    }

    fun generateHardwareEcdsaKey(alias: String): ByteArray {
        val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .build()
        kpg.initialize(spec)
        val kp = kpg.generateKeyPair()
        return kp.public.encoded
    }

    fun signWithHardwareEcdsa(alias: String, message: ByteArray): ByteArray {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val entry = ks.getEntry(alias, null) as? KeyStore.PrivateKeyEntry
            ?: throw IllegalStateException("Tsy hita ao amin'ny AndroidKeyStore ny lakile '$alias'")
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(entry.privateKey)
        signer.update(message)
        return signer.sign()
    }

    fun deleteHardwareKey(alias: String) {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(alias)) ks.deleteEntry(alias)
        }
    }

    fun buildSignedJsonEnvelope(
        payload: String,
        signature: String,
        algorithm: CryptoAlgorithm,
        encoding: ByteEncoding,
        keyId: String,
        timestamp: String,
        envelopeMode: EnvelopeMode,
    ): String {
        val escapedPayload = escapeJson(payload)
        val sha256 = ByteCodecs.sha256Hex(payload)
        return buildString {
            appendLine("{")
            appendLine("  \"version\": \"1.5\",")
            appendLine("  \"keyId\": \"${escapeJson(keyId)}\",")
            appendLine("  \"algorithm\": \"${algorithm.headerValue}\",")
            appendLine("  \"encoding\": \"${encoding.label.lowercase()}\",")
            appendLine("  \"mode\": \"${envelopeMode.name.lowercase()}\",")
            appendLine("  \"timestamp\": \"$timestamp\",")
            appendLine("  \"sha256\": \"$sha256\",")
            appendLine("  \"signature\": \"${escapeJson(signature)}\",")
            appendLine("  \"payload\": \"$escapedPayload\"")
            append("}")
        }
    }

    fun buildHttpHeadersBlock(
        keyId: String,
        algorithm: CryptoAlgorithm,
        timestamp: String,
        signature: String,
    ): String = buildString {
        appendLine("X-CPF-Version: 1.5")
        appendLine("X-CPF-Key-Id: $keyId")
        appendLine("X-CPF-Algorithm: ${algorithm.headerValue}")
        appendLine("X-CPF-Timestamp: $timestamp")
        append("X-CPF-Signature: $signature")
    }

    fun buildCurlCommand(
        url: String,
        keyId: String,
        algorithm: CryptoAlgorithm,
        timestamp: String,
        signature: String,
        bodyJson: String,
        bearerToken: String = "",
    ): String = buildString {
        val safeUrl = url.ifBlank { "https://api.your-cashpointf-server.com/v1.5/verify" }
        val escapedBody = bodyJson.replace("'", "'\"'\"'")
        appendLine("curl -X POST '$safeUrl' \\")
        appendLine("  -H 'Content-Type: application/json' \\")
        appendLine("  -H 'X-CPF-Version: 1.5' \\")
        appendLine("  -H 'X-CPF-Key-Id: $keyId' \\")
        appendLine("  -H 'X-CPF-Algorithm: ${algorithm.headerValue}' \\")
        appendLine("  -H 'X-CPF-Timestamp: $timestamp' \\")
        if (signature.isNotBlank()) {
            appendLine("  -H 'X-CPF-Signature: $signature' \\")
        }
        if (bearerToken.isNotBlank()) {
            appendLine("  -H 'Authorization: Bearer <TOKEN>' \\")
        }
        append("  -d '$escapedBody'")
    }

    private fun escapeJson(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }
}
