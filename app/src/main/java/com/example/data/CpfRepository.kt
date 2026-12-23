package com.example.data

import android.content.Context
import androidx.room.Room
import com.example.crypto.ByteCodecs
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.CryptoEngine
import com.example.crypto.Ed25519
import com.example.crypto.SecureKeyVault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

class CpfRepository(context: Context) {

    private val vault = SecureKeyVault(context.applicationContext)
    private val db = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "cpf_sign_local.db",
    ).addMigrations(MIGRATION_1_2).build()

    private val auditDao = db.auditDao()
    private val keyDao = db.savedKeyDao()
    private val licenseDao = db.issuedLicenseDao()

    private val pinnedKey: SavedKey by lazy {
        val inspection = CryptoEngine.inspectKey(CryptoEngine.PINNED_DEFAULT_KEY_ID)
        SavedKey(
            id = PINNED_ID,
            label = CryptoEngine.PINNED_KEY_LABEL,
            keyValue = CryptoEngine.PINNED_DEFAULT_KEY_ID,
            algorithm = CryptoAlgorithm.ED25519,
            origin = KeyOrigin.PINNED_DEFAULT,
            fingerprint = inspection.sha256Fingerprint,
            createdAtMillis = 0L,
        )
    }

    val keys: Flow<List<SavedKey>> = keyDao.observeAll().map { entities ->
        val custom = entities.mapNotNull { e ->
            runCatching {
                SavedKey(
                    id = e.id,
                    label = e.label,
                    keyValue = e.keyValue,
                    algorithm = CryptoAlgorithm.valueOf(e.algorithm),
                    origin = KeyOrigin.valueOf(e.origin),
                    fingerprint = e.fingerprint,
                    encryptedSeed = e.encryptedSeed,
                    keystoreAlias = e.keystoreAlias,
                    createdAtMillis = e.createdAtMillis,
                )
            }.getOrNull()
        }
        // Always pin the CashPointF Cloud v1.5 default key first, unless the user unlocked its private seed
        val matchingUnlocked = custom.firstOrNull {
            it.keyValue == CryptoEngine.PINNED_DEFAULT_KEY_ID && it.canSign
        }
        if (matchingUnlocked != null) {
            listOf(matchingUnlocked.copy(origin = KeyOrigin.LOCAL_ED25519_PAIR)) +
                custom.filterNot { it.id == matchingUnlocked.id }
        } else {
            listOf(pinnedKey) + custom
        }
    }

    val auditLogs: Flow<List<AuditRecord>> = auditDao.observeAll().map { entities ->
        entities.mapNotNull { e ->
            runCatching {
                AuditRecord(
                    id = e.id,
                    type = AuditType.valueOf(e.type),
                    status = e.status,
                    isSuccess = e.isSuccess,
                    algorithm = e.algorithm,
                    keyId = e.keyId,
                    payloadPreview = e.payloadPreview,
                    signaturePreview = e.signaturePreview,
                    sha256Hex = e.sha256Hex,
                    details = e.details,
                    timestampMillis = e.timestampMillis,
                )
            }.getOrNull()
        }
    }

    private val _cloudConfig = MutableStateFlow(loadCloudConfig())
    val cloudConfig: StateFlow<CloudConfig> = _cloudConfig.asStateFlow()

    private fun loadCloudConfig(): CloudConfig = CloudConfig(
        baseUrl = vault.getPlainPref(KEY_BASE_URL, ""),
        healthPath = vault.getPlainPref(KEY_HEALTH_PATH, "/health"),
        verifyPath = vault.getPlainPref(KEY_VERIFY_PATH, "/v1.5/verify"),
        signPath = vault.getPlainPref(KEY_SIGN_PATH, "/v1.5/sign"),
        keyId = vault.getPlainPref(KEY_CLOUD_KEY_ID, CryptoEngine.PINNED_DEFAULT_KEY_ID),
        bearerToken = vault.getEncryptedString(KEY_BEARER_TOKEN),
        httpsOnly = vault.getPlainBool(KEY_HTTPS_ONLY, true),
        timeoutSeconds = vault.getPlainPref(KEY_TIMEOUT, "15").toIntOrNull()?.coerceIn(5, 60) ?: 15,
    )

    fun saveCloudConfig(config: CloudConfig) {
        val cleaned = config.copy(
            baseUrl = config.baseUrl.trim().trimEnd('/'),
            healthPath = ensureLeadingSlash(config.healthPath.ifBlank { "/health" }),
            verifyPath = ensureLeadingSlash(config.verifyPath.ifBlank { "/v1.5/verify" }),
            signPath = ensureLeadingSlash(config.signPath.ifBlank { "/v1.5/sign" }),
            keyId = config.keyId.trim().ifBlank { CryptoEngine.PINNED_DEFAULT_KEY_ID },
            timeoutSeconds = config.timeoutSeconds.coerceIn(5, 60),
        )
        vault.putPlainPref(KEY_BASE_URL, cleaned.baseUrl)
        vault.putPlainPref(KEY_HEALTH_PATH, cleaned.healthPath)
        vault.putPlainPref(KEY_VERIFY_PATH, cleaned.verifyPath)
        vault.putPlainPref(KEY_SIGN_PATH, cleaned.signPath)
        vault.putPlainPref(KEY_CLOUD_KEY_ID, cleaned.keyId)
        vault.putEncryptedString(KEY_BEARER_TOKEN, cleaned.bearerToken.trim())
        vault.putPlainBool(KEY_HTTPS_ONLY, cleaned.httpsOnly)
        vault.putPlainPref(KEY_TIMEOUT, cleaned.timeoutSeconds.toString())
        _cloudConfig.value = cleaned
    }

    suspend fun generateEd25519Key(label: String): SavedKey {
        val pair = Ed25519.generateKeyPair()
        val pubB64 = ByteCodecs.encodeBase64Url(pair.publicKey32)
        val encryptedSeed = vault.encryptToBase64(pair.seed32)
        val fp = ByteCodecs.shortFingerprint(pair.publicKey32)
        val entity = SavedKeyEntity(
            id = UUID.randomUUID().toString(),
            label = label.trim().ifBlank { "Ed25519 Device Key" },
            keyValue = pubB64,
            algorithm = CryptoAlgorithm.ED25519.name,
            origin = KeyOrigin.LOCAL_ED25519_PAIR.name,
            fingerprint = fp,
            encryptedSeed = encryptedSeed,
            keystoreAlias = null,
            createdAtMillis = System.currentTimeMillis(),
        )
        keyDao.upsert(entity)
        return SavedKey(
            id = entity.id,
            label = entity.label,
            keyValue = entity.keyValue,
            algorithm = CryptoAlgorithm.ED25519,
            origin = KeyOrigin.LOCAL_ED25519_PAIR,
            fingerprint = fp,
            encryptedSeed = encryptedSeed,
        )
    }

    suspend fun importEd25519Seed(label: String, rawSeed: String): SavedKey {
        val bytes = try {
            ByteCodecs.decodeBase64Flexible(rawSeed)
        } catch (_: Exception) {
            ByteCodecs.decodeHex(rawSeed)
        }
        val seed32 = when (bytes.size) {
            32 -> bytes
            64 -> bytes.copyOfRange(0, 32)
            else -> throw IllegalArgumentException("Ed25519 seed tokony ho 32 bytes na 64 bytes (nahita ${bytes.size} bytes)")
        }
        val pub = Ed25519.derivePublicKey(seed32)
        val pubB64 = ByteCodecs.encodeBase64Url(pub)
        val matchesPinned = pubB64 == CryptoEngine.PINNED_DEFAULT_KEY_ID
        val encryptedSeed = vault.encryptToBase64(seed32)
        val fp = ByteCodecs.shortFingerprint(pub)
        val finalLabel = label.trim().ifBlank {
            if (matchesPinned) "CashPointF Pinned (Unlocked)" else "Ed25519 Imported"
        }
        val entity = SavedKeyEntity(
            id = if (matchesPinned) "pinned_unlocked" else UUID.randomUUID().toString(),
            label = finalLabel,
            keyValue = pubB64,
            algorithm = CryptoAlgorithm.ED25519.name,
            origin = KeyOrigin.LOCAL_ED25519_PAIR.name,
            fingerprint = fp,
            encryptedSeed = encryptedSeed,
            keystoreAlias = null,
            createdAtMillis = System.currentTimeMillis(),
        )
        keyDao.upsert(entity)
        return SavedKey(
            id = entity.id,
            label = entity.label,
            keyValue = entity.keyValue,
            algorithm = CryptoAlgorithm.ED25519,
            origin = KeyOrigin.LOCAL_ED25519_PAIR,
            fingerprint = fp,
            encryptedSeed = encryptedSeed,
        )
    }

    suspend fun generateHardwareEcdsaKey(label: String): SavedKey {
        val alias = "cpf_ecdsa_${System.currentTimeMillis()}"
        val pubDer = CryptoEngine.generateHardwareEcdsaKey(alias)
        val pubB64 = ByteCodecs.encodeBase64Url(pubDer)
        val fp = ByteCodecs.shortFingerprint(pubDer)
        val entity = SavedKeyEntity(
            id = UUID.randomUUID().toString(),
            label = label.trim().ifBlank { "ECDSA P-256 (Keystore)" },
            keyValue = pubB64,
            algorithm = CryptoAlgorithm.ECDSA_P256.name,
            origin = KeyOrigin.ANDROID_KEYSTORE_ECDSA.name,
            fingerprint = fp,
            encryptedSeed = null,
            keystoreAlias = alias,
            createdAtMillis = System.currentTimeMillis(),
        )
        keyDao.upsert(entity)
        return SavedKey(
            id = entity.id,
            label = entity.label,
            keyValue = entity.keyValue,
            algorithm = CryptoAlgorithm.ECDSA_P256,
            origin = KeyOrigin.ANDROID_KEYSTORE_ECDSA,
            fingerprint = fp,
            keystoreAlias = alias,
        )
    }

    suspend fun importPublicKey(
        label: String,
        rawPublicKey: String,
        algorithm: CryptoAlgorithm,
    ): SavedKey {
        val trimmed = rawPublicKey.trim()
        require(trimmed.isNotEmpty()) { "Ampidiro ny public key" }
        val inspection = CryptoEngine.inspectKey(trimmed)
        if (algorithm == CryptoAlgorithm.ED25519 && inspection.decodedByteLength != 32) {
            throw IllegalArgumentException("Ed25519 public key tokony ho 32 bytes (nahita ${inspection.decodedByteLength ?: "invalid"})")
        }
        val entity = SavedKeyEntity(
            id = UUID.randomUUID().toString(),
            label = label.trim().ifBlank { "${algorithm.displayName} Public Key" },
            keyValue = trimmed,
            algorithm = algorithm.name,
            origin = KeyOrigin.IMPORTED_PUBLIC.name,
            fingerprint = inspection.sha256Fingerprint,
            encryptedSeed = null,
            keystoreAlias = null,
            createdAtMillis = System.currentTimeMillis(),
        )
        keyDao.upsert(entity)
        return SavedKey(
            id = entity.id,
            label = entity.label,
            keyValue = entity.keyValue,
            algorithm = algorithm,
            origin = KeyOrigin.IMPORTED_PUBLIC,
            fingerprint = entity.fingerprint,
        )
    }

    fun decryptSeed(key: SavedKey): ByteArray? {
        val enc = key.encryptedSeed ?: return null
        return vault.decryptFromBase64(enc)
    }

    suspend fun deleteKey(key: SavedKey) {
        if (key.isPinned) return
        key.keystoreAlias?.let { CryptoEngine.deleteHardwareKey(it) }
        keyDao.deleteById(key.id)
    }

    suspend fun logAudit(
        type: AuditType,
        status: String,
        isSuccess: Boolean,
        algorithm: String,
        keyId: String,
        payload: String,
        signature: String,
        details: String,
    ) {
        auditDao.insert(
            AuditEntity(
                type = type.name,
                status = status,
                isSuccess = isSuccess,
                algorithm = algorithm,
                keyId = keyId,
                payloadPreview = payload.replace('\n', ' ').take(120),
                signaturePreview = signature.take(80),
                sha256Hex = if (payload.isNotEmpty()) ByteCodecs.sha256Hex(payload) else "",
                details = details,
                timestampMillis = System.currentTimeMillis(),
            )
        )
    }

    val issuedLicenses: Flow<List<IssuedLicense>> = licenseDao.observeAll().map { entities ->
        entities.map { e ->
            IssuedLicense(
                id = e.id,
                accountId = e.accountId,
                email = e.email,
                token = e.token,
                issuedAtEpochSec = e.issuedAtEpochSec,
                expiresAtEpochSec = e.expiresAtEpochSec,
                durationDays = e.durationDays,
                isLifetime = e.isLifetime,
                isRevoked = e.isRevoked,
                keyLabel = e.keyLabel,
                note = e.note,
            )
        }
    }

    suspend fun saveIssuedLicense(
        accountId: String,
        email: String,
        token: String,
        issuedAtEpochSec: Long,
        expiresAtEpochSec: Long,
        durationDays: Int,
        isLifetime: Boolean,
        keyLabel: String,
        note: String,
    ) {
        licenseDao.insert(
            IssuedLicenseEntity(
                accountId = accountId,
                email = email,
                token = token,
                issuedAtEpochSec = issuedAtEpochSec,
                expiresAtEpochSec = expiresAtEpochSec,
                durationDays = durationDays,
                isLifetime = isLifetime,
                isRevoked = false,
                keyLabel = keyLabel,
                note = note,
            )
        )
    }

    suspend fun setLicenseRevoked(id: Long, revoked: Boolean) =
        licenseDao.setRevoked(id, revoked)

    suspend fun deleteIssuedLicense(id: Long) =
        licenseDao.deleteById(id)

    suspend fun deleteAudit(id: Long) = auditDao.deleteById(id)

    suspend fun clearAuditLogs() = auditDao.clearAll()

    private fun ensureLeadingSlash(path: String): String {
        val p = path.trim()
        return if (p.startsWith("/")) p else "/$p"
    }

    companion object {
        const val PINNED_ID = "pinned_default_cashpointf_v15"
        private const val KEY_BASE_URL = "cloud_base_url"
        private const val KEY_HEALTH_PATH = "cloud_health_path"
        private const val KEY_VERIFY_PATH = "cloud_verify_path"
        private const val KEY_SIGN_PATH = "cloud_sign_path"
        private const val KEY_CLOUD_KEY_ID = "cloud_key_id"
        private const val KEY_BEARER_TOKEN = "cloud_bearer_token"
        private const val KEY_HTTPS_ONLY = "cloud_https_only"
        private const val KEY_TIMEOUT = "cloud_timeout"
    }
}
