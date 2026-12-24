package com.example.crypto

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Pure-Kotlin salted SHA-256 PIN hashing & verification helper.
 * Never stores plaintext PINs on disk — only the random salt + digest
 * encrypted inside [SecureKeyVault] (AndroidKeyStore AES-256-GCM).
 */
object PinHashHelper {

    const val PIN_LENGTH = 4
    private const val SALT_BYTES = 16
    private const val HASH_ITERATIONS = 10_000

    fun isValidPinFormat(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }

    fun generateSalt(): ByteArray =
        ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun hashPin(pin: String, salt: ByteArray): ByteArray {
        var digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        var hash = digest.digest()
        // Lightweight key stretching suitable for local PIN verification on mobile CPUs
        repeat(HASH_ITERATIONS - 1) {
            digest = MessageDigest.getInstance("SHA-256")
            digest.update(hash)
            digest.update(salt)
            hash = digest.digest()
        }
        return hash
    }

    fun verifyPin(pin: String, salt: ByteArray, expectedHash: ByteArray): Boolean {
        if (!isValidPinFormat(pin) || salt.isEmpty() || expectedHash.isEmpty()) return false
        val actual = hashPin(pin, salt)
        return ByteCodecs.constantTimeEquals(actual, expectedHash)
    }

    fun encodeRecord(salt: ByteArray, hash: ByteArray): String =
        "${ByteCodecs.encodeBase64Url(salt)}.${ByteCodecs.encodeBase64Url(hash)}"

    fun decodeRecord(encoded: String): Pair<ByteArray, ByteArray>? {
        val parts = encoded.split('.')
        if (parts.size != 2) return null
        return runCatching {
            val salt = ByteCodecs.decodeBase64Flexible(parts[0])
            val hash = ByteCodecs.decodeBase64Flexible(parts[1])
            if (salt.isEmpty() || hash.size != 32) null else salt to hash
        }.getOrNull()
    }
}

/**
 * Manages the local app passcode/PIN lock ("kaody miditra") persisted in [SecureKeyVault].
 */
class AppLockManager(private val vault: SecureKeyVault) {

    fun hasPinSet(): Boolean = vault.getEncryptedString(KEY_PIN_RECORD).isNotBlank()

    fun isLockEnabled(): Boolean =
        hasPinSet() && vault.getPlainBool(KEY_LOCK_ENABLED, true)

    fun hasSkippedInitialSetup(): Boolean =
        vault.getPlainBool(KEY_SETUP_SKIPPED, false)

    fun markInitialSetupSkipped() {
        vault.putPlainBool(KEY_SETUP_SKIPPED, true)
    }

    fun isAutoLockOnBackground(): Boolean =
        vault.getPlainBool(KEY_AUTO_LOCK_BG, true)

    fun setAutoLockOnBackground(enabled: Boolean) {
        vault.putPlainBool(KEY_AUTO_LOCK_BG, enabled)
    }

    fun shouldPromptSetupOnLaunch(): Boolean =
        !hasPinSet() && !hasSkippedInitialSetup()

    fun setPin(pin: String) {
        require(PinHashHelper.isValidPinFormat(pin)) {
            "Tokony ho isa ${PinHashHelper.PIN_LENGTH} ny kaody PIN."
        }
        val salt = PinHashHelper.generateSalt()
        val hash = PinHashHelper.hashPin(pin, salt)
        vault.putEncryptedString(KEY_PIN_RECORD, PinHashHelper.encodeRecord(salt, hash))
        vault.putPlainBool(KEY_LOCK_ENABLED, true)
        vault.putPlainBool(KEY_SETUP_SKIPPED, false)
    }

    fun verifyPin(pin: String): Boolean {
        val encoded = vault.getEncryptedString(KEY_PIN_RECORD)
        if (encoded.isBlank()) return false
        val (salt, hash) = PinHashHelper.decodeRecord(encoded) ?: return false
        return PinHashHelper.verifyPin(pin, salt, hash)
    }

    fun setLockEnabled(enabled: Boolean) {
        if (enabled && !hasPinSet()) return
        vault.putPlainBool(KEY_LOCK_ENABLED, enabled)
    }

    fun clearPin() {
        vault.putEncryptedString(KEY_PIN_RECORD, "")
        vault.putPlainBool(KEY_LOCK_ENABLED, false)
        vault.putPlainBool(KEY_SETUP_SKIPPED, true)
    }

    companion object {
        private const val KEY_PIN_RECORD = "app_lock_pin_record_v1"
        private const val KEY_LOCK_ENABLED = "app_lock_enabled_v1"
        private const val KEY_SETUP_SKIPPED = "app_lock_setup_skipped_v1"
        private const val KEY_AUTO_LOCK_BG = "app_lock_auto_bg_v1"
    }
}
