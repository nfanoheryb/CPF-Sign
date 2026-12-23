package com.example.data

import com.example.crypto.ByteEncoding
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.CryptoEngine
import com.example.crypto.EnvelopeMode

enum class KeyOrigin {
    PINNED_DEFAULT,
    IMPORTED_PUBLIC,
    LOCAL_ED25519_PAIR,
    ANDROID_KEYSTORE_ECDSA,
}

data class SavedKey(
    val id: String,
    val label: String,
    val keyValue: String,
    val algorithm: CryptoAlgorithm,
    val origin: KeyOrigin,
    val fingerprint: String,
    val encryptedSeed: String? = null,
    val keystoreAlias: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    val canSign: Boolean
        get() = origin == KeyOrigin.ANDROID_KEYSTORE_ECDSA ||
            (origin == KeyOrigin.LOCAL_ED25519_PAIR && !encryptedSeed.isNullOrBlank())

    val isPinned: Boolean
        get() = origin == KeyOrigin.PINNED_DEFAULT
}

enum class AuditType(val label: String) {
    VERIFY("VERIFY"),
    SIGN("SIGN"),
    CLOUD("CLOUD"),
}

data class AuditRecord(
    val id: Long = 0,
    val type: AuditType,
    val status: String,
    val isSuccess: Boolean,
    val algorithm: String,
    val keyId: String,
    val payloadPreview: String,
    val signaturePreview: String,
    val sha256Hex: String,
    val details: String,
    val timestampMillis: Long = System.currentTimeMillis(),
)

sealed interface VerifyResult {
    data object Idle : VerifyResult
    data object Working : VerifyResult
    data class Valid(
        val algorithm: CryptoAlgorithm,
        val keyId: String,
        val fingerprint: String,
        val payloadSha256: String,
        val signingInputPreview: String,
        val timestamp: String,
        val durationMs: Long,
    ) : VerifyResult

    data class Invalid(
        val algorithm: CryptoAlgorithm,
        val keyId: String,
        val reason: String,
        val payloadSha256: String,
        val durationMs: Long,
    ) : VerifyResult

    data class Error(val message: String) : VerifyResult
}

data class SignResult(
    val algorithm: CryptoAlgorithm,
    val keyId: String,
    val payload: String,
    val signatureBytes: ByteArray,
    val timestamp: String,
    val envelopeMode: EnvelopeMode,
    val payloadSha256: String,
    val signingInputPreview: String,
    val durationMs: Long,
) {
    fun signatureIn(encoding: ByteEncoding): String =
        com.example.crypto.ByteCodecs.encode(signatureBytes, encoding)
}

data class CloudConfig(
    val baseUrl: String = "",
    val healthPath: String = "/health",
    val verifyPath: String = "/v1.5/verify",
    val signPath: String = "/v1.5/sign",
    val keyId: String = CryptoEngine.PINNED_DEFAULT_KEY_ID,
    val bearerToken: String = "",
    val httpsOnly: Boolean = true,
    val timeoutSeconds: Int = 15,
)

data class CloudCallResult(
    val action: String,
    val url: String,
    val httpCode: Int?,
    val isSuccess: Boolean,
    val latencyMs: Long,
    val responseBody: String,
    val responseHeaders: String,
    val extractedSignature: String? = null,
    val errorMessage: String? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
)
