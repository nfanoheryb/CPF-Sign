package com.example.crypto

import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class LicenseRequestData(
    val accountId: String = "",
    val email: String = "",
    val durationDays: Int = 30, // 0 = Lifetime / Mandrakizay
    val isLifetime: Boolean = false,
    val note: String = "",
)

data class LicensePayload(
    val version: String,
    val app: String,
    val accountId: String,
    val email: String,
    val issuedAtEpochSec: Long,
    val expiresAtEpochSec: Long, // 0L when isLifetime == true
    val durationDays: Int, // 0 when isLifetime == true
    val keyId: String,
    val isLifetime: Boolean = false,
    val note: String = "",
) {
    fun toCanonicalJson(): String {
        val sb = StringBuilder()
        sb.append("{")
        sb.append("\"app\":\"${esc(app)}\",")
        sb.append("\"days\":$durationDays,")
        sb.append("\"email\":\"${esc(email)}\",")
        sb.append("\"exp\":${if (isLifetime) 0L else expiresAtEpochSec},")
        sb.append("\"iat\":$issuedAtEpochSec,")
        sb.append("\"id\":\"${esc(accountId)}\",")
        sb.append("\"keyId\":\"${esc(keyId)}\",")
        if (isLifetime) {
            sb.append("\"life\":true,")
        }
        if (note.isNotBlank()) {
            sb.append("\"note\":\"${esc(note)}\",")
        }
        sb.append("\"v\":\"${esc(version)}\"")
        sb.append("}")
        return sb.toString()
    }

    private fun esc(s: String): String = buildString(s.length) {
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

sealed interface LicenseVerifyOutcome {
    data object Idle : LicenseVerifyOutcome
    data class Valid(
        val payload: LicensePayload,
        val isExpired: Boolean,
        val isLifetime: Boolean,
        val isRevokedLocally: Boolean,
        val daysRemaining: Long,
        val usedKeyLabel: String,
        val usedKeyId: String,
    ) : LicenseVerifyOutcome

    data class Invalid(
        val title: String,
        val message: String,
        val payload: LicensePayload? = null,
    ) : LicenseVerifyOutcome
}

object LicenseHelper {

    const val TOKEN_PREFIX = "CPF1"
    const val LIFETIME_DAYS = 0

    /**
     * Parses a pasted WhatsApp message OR a full https://wa.me/...?text=... URL
     * to extract Account ID (e.g. CPF-680729), Gmail, and duration days (0 = lifetime).
     */
    fun parseWhatsAppRequest(rawInput: String): LicenseRequestData? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val decoded = if (trimmed.contains("text=", ignoreCase = true) || trimmed.contains("%20")) {
            val queryPart = if (trimmed.contains("text=", ignoreCase = true)) {
                trimmed.substringAfter("text=").substringBefore("&")
            } else {
                trimmed
            }
            runCatching { URLDecoder.decode(queryPart, "UTF-8") }.getOrDefault(trimmed)
        } else {
            trimmed
        }

        val idRegex = Regex("""(?:CPF[-_ ]?[A-Za-z0-9]{4,12})""", RegexOption.IGNORE_CASE)
        val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
        val lifetimeRegex = Regex("""(mandrakizay|lifetime|forever|illimit[eé])""", RegexOption.IGNORE_CASE)
        val daysRegex = Regex("""(\d+)\s*(?:andro|days?|d\b)""", RegexOption.IGNORE_CASE)
        val monthsRegex = Regex("""(\d+)\s*(?:volana|mois|months?)""", RegexOption.IGNORE_CASE)
        val yearsRegex = Regex("""(\d+)\s*(?:taona|ans?|years?)""", RegexOption.IGNORE_CASE)

        val accountId = idRegex.find(decoded)?.value?.uppercase()?.replace(" ", "-") ?: ""
        val email = emailRegex.find(decoded)?.value?.lowercase() ?: ""
        val isLife = lifetimeRegex.containsMatchIn(decoded)
        val days = when {
            isLife -> LIFETIME_DAYS
            daysRegex.containsMatchIn(decoded) ->
                (daysRegex.find(decoded)!!.groupValues[1].toIntOrNull() ?: 30).coerceIn(1, 3650)
            monthsRegex.containsMatchIn(decoded) ->
                ((monthsRegex.find(decoded)!!.groupValues[1].toIntOrNull() ?: 1) * 30).coerceIn(1, 3650)
            yearsRegex.containsMatchIn(decoded) ->
                ((yearsRegex.find(decoded)!!.groupValues[1].toIntOrNull() ?: 1) * 365).coerceIn(1, 3650)
            else -> 30
        }

        if (accountId.isEmpty() && email.isEmpty()) return null
        return LicenseRequestData(
            accountId = accountId,
            email = email,
            durationDays = days,
            isLifetime = isLife,
        )
    }

    /**
     * Creates a compact signed license token: CPF1.<base64url(json)>.<base64url(ed25519_sig)>
     */
    fun signLicenseToken(
        payload: LicensePayload,
        seedBytes: ByteArray,
    ): String {
        val jsonBytes = payload.toCanonicalJson().toByteArray(Charsets.UTF_8)
        val sigBytes = Ed25519.sign(jsonBytes, seedBytes)
        val pB64 = ByteCodecs.encodeBase64Url(jsonBytes)
        val sB64 = ByteCodecs.encodeBase64Url(sigBytes)
        return "$TOKEN_PREFIX.$pB64.$sB64"
    }

    /**
     * Decodes a CPF1.<payload>.<sig> OR CPF1-<payload>.<sig> (or CPF1-<payload>-<sig>) token
     * and verifies it against the provided public keys.
     */
    fun verifyLicenseToken(
        rawToken: String,
        candidateKeys: List<Pair<String, String>>, // (label, base64urlPubKey)
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
        revokedTokens: Set<String> = emptySet(),
    ): LicenseVerifyOutcome {
        val cleaned = rawToken.trim().replace("\\s+".toRegex(), "")
        if (cleaned.isEmpty()) {
            return LicenseVerifyOutcome.Invalid(
                title = "Tsy misy lakile",
                message = "Apetaho aloha ny lakile lisansa (manomboka amin'ny CPF1. na CPF1-).",
            )
        }
        val parts = parseTokenParts(cleaned)
        if (parts == null) {
            return LicenseVerifyOutcome.Invalid(
                title = "Tsy lakile lisansa io",
                message = "Ny lakile lisansa dia tokony hanomboka amin'ny 'CPF1.' na 'CPF1-'. Aza apetaka eto ny kaomandy Termux na rohy WhatsApp.",
            )
        }
        val (payloadB64, sigB64) = parts

        val payloadBytes = try {
            ByteCodecs.decodeBase64Flexible(payloadB64)
        } catch (_: Exception) {
            return LicenseVerifyOutcome.Invalid(
                title = "Endrika diso",
                message = "Tsy azo vakiana ny vontoatin'ilay lisansa (payload simba).",
            )
        }

        val sigBytes = try {
            ByteCodecs.decodeBase64Flexible(sigB64)
        } catch (_: Exception) {
            return LicenseVerifyOutcome.Invalid(
                title = "Sonia diso",
                message = "Tsy azo vakiana ny sonian'ilay lisansa (signature simba).",
            )
        }

        if (sigBytes.size != 64) {
            return LicenseVerifyOutcome.Invalid(
                title = "Sonia tsy feno",
                message = "Tokony ho 64 bytes ny sonia Ed25519 (nahita ${sigBytes.size} bytes). Jereo sao nisy tapaka tamin'ny copy-paste.",
            )
        }

        val payload = parsePayloadJson(String(payloadBytes, Charsets.UTF_8))

        for ((label, pubB64) in candidateKeys) {
            val pubBytes = runCatching { ByteCodecs.decodeBase64Flexible(pubB64) }.getOrNull() ?: continue
            if (pubBytes.size != 32) continue
            val ok = runCatching { Ed25519.verify(payloadBytes, sigBytes, pubBytes) }.getOrDefault(false)
            if (ok) {
                val validPayload = payload ?: LicensePayload(
                    version = "1.5",
                    app = "CashPointF",
                    accountId = "—",
                    email = "—",
                    issuedAtEpochSec = nowEpochSec,
                    expiresAtEpochSec = 0L,
                    durationDays = 0,
                    keyId = pubB64,
                    isLifetime = true,
                )
                val lifetime = validPayload.isLifetime || validPayload.expiresAtEpochSec == 0L
                val isRevoked = revokedTokens.contains(cleaned)
                val diffSec = if (lifetime) Long.MAX_VALUE else validPayload.expiresAtEpochSec - nowEpochSec
                val daysRemaining = when {
                    lifetime -> -1L
                    diffSec >= 0 -> (diffSec + 86399L) / 86400L
                    else -> diffSec / 86400L
                }
                return LicenseVerifyOutcome.Valid(
                    payload = validPayload,
                    isExpired = !lifetime && diffSec < 0,
                    isLifetime = lifetime,
                    isRevokedLocally = isRevoked,
                    daysRemaining = daysRemaining,
                    usedKeyLabel = label,
                    usedKeyId = pubB64,
                )
            }
        }

        return LicenseVerifyOutcome.Invalid(
            title = "LISANSA DISO (INVALID)",
            message = "Tsy mifanaraka amin'ny lakile voatahiry ity lisansa ity, na novaina ny votoatiny.",
            payload = payload,
        )
    }

    /**
     * Parses `CPF1.<payload>.<sig>`, `CPF1-<payload>.<sig>`, or `CPF1-<payload>-<sig>` tokens.
     * Note: Base64url may itself contain `-`, so dot-splitting is preferred first.
     */
    private fun parseTokenParts(cleaned: String): Pair<String, String>? {
        val prefixLen = TOKEN_PREFIX.length
        if (cleaned.length <= prefixLen + 2) return null
        if (!cleaned.substring(0, prefixLen).equals(TOKEN_PREFIX, ignoreCase = true)) return null
        val sep = cleaned[prefixLen]
        if (sep != '.' && sep != '-') return null

        val rest = cleaned.substring(prefixLen + 1)
        val dotParts = rest.split('.')
        if (dotParts.size == 2 && dotParts[0].isNotBlank() && dotParts[1].isNotBlank()) {
            return dotParts[0] to dotParts[1]
        }
        // Fallback for `CPF1-<b64u_payload>-<86char_b64u_sig>`: Ed25519 64B sig is 86 chars in unpadded base64url (88 padded)
        if (sep == '-' && rest.length > 90) {
            for (sigLen in listOf(86, 88)) {
                val splitIdx = rest.length - sigLen - 1
                if (splitIdx > 4 && rest[splitIdx] == '-') {
                    return rest.substring(0, splitIdx) to rest.substring(splitIdx + 1)
                }
            }
        }
        return null
    }

    fun parsePayloadJson(json: String): LicensePayload? = runCatching {
        fun str(key: String): String {
            val r = Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""")
            return r.find(json)?.groupValues?.get(1)
                ?.replace("\\\"", "\"")
                ?.replace("\\\\", "\\")
                ?.replace("\\n", "\n")
                ?: ""
        }

        fun num(key: String): Long? {
            val r = Regex(""""$key"\s*:\s*(-?\d+)""")
            return r.find(json)?.groupValues?.get(1)?.toLongOrNull()
        }

        val id = str("id")
        val email = str("email")
        val exp = num("exp") ?: return@runCatching null
        val iat = num("iat") ?: exp
        val lifeFlag = Regex(""""life"\s*:\s*true""").containsMatchIn(json) || exp == 0L
        val days = if (lifeFlag) 0 else (num("days")?.toInt() ?: ((exp - iat) / 86400L).toInt().coerceAtLeast(1))
        LicensePayload(
            version = str("v").ifBlank { "1.5" },
            app = str("app").ifBlank { "CashPointF" },
            accountId = id,
            email = email,
            issuedAtEpochSec = iat,
            expiresAtEpochSec = if (lifeFlag) 0L else exp,
            durationDays = days,
            keyId = str("keyId"),
            isLifetime = lifeFlag,
            note = str("note"),
        )
    }.getOrNull()

    fun formatDate(epochSec: Long): String {
        if (epochSec == 0L) return "Mandrakizay"
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        sdf.timeZone = TimeZone.getDefault()
        return sdf.format(Date(epochSec * 1000L))
    }

    fun buildWhatsAppReply(payload: LicensePayload, token: String): String = buildString {
        appendLine("Salama tompoko,")
        appendLine("Ity ny lakile lisansa CashPointF Cloud-nao:")
        appendLine()
        appendLine("• ID Kaonty: ${payload.accountId}")
        if (payload.email.isNotBlank()) appendLine("• Gmail: ${payload.email}")
        if (payload.isLifetime || payload.expiresAtEpochSec == 0L) {
            appendLine("• Faharetany: Maharitra mandrakizay")
            appendLine("• Hifarana: Tsy misy fetra")
        } else {
            appendLine("• Faharetany: ${payload.durationDays} andro")
            appendLine("• Hifarana: ${formatDate(payload.expiresAtEpochSec)}")
        }
        appendLine()
        appendLine("Lakile lisansa (copy-paste):")
        append(token)
    }
}
