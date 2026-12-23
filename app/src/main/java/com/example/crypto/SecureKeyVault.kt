package com.example.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive local secrets (Ed25519 private seeds, optional Cloud v1.5 bearer tokens)
 * using an AndroidKeyStore AES-256-GCM master key so no plaintext secrets ever touch disk.
 */
class SecureKeyVault(private val context: Context) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    fun encryptToBase64(plaintext: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plaintext)
        val packed = ByteArray(1 + iv.size + ct.size)
        packed[0] = iv.size.toByte()
        iv.copyInto(packed, 1)
        ct.copyInto(packed, 1 + iv.size)
        return ByteCodecs.encodeBase64Url(packed)
    }

    fun decryptFromBase64(encoded: String): ByteArray? {
        return runCatching {
            val packed = ByteCodecs.decodeBase64Flexible(encoded)
            if (packed.size < 2) return null
            val ivLen = packed[0].toInt() and 0xFF
            if (packed.size < 1 + ivLen + 16) return null
            val iv = packed.copyOfRange(1, 1 + ivLen)
            val ct = packed.copyOfRange(1 + ivLen, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(128, iv))
            cipher.doFinal(ct)
        }.getOrNull()
    }

    fun putEncryptedString(key: String, value: String) {
        if (value.isEmpty()) {
            prefs.edit().remove(key).apply()
            return
        }
        val enc = encryptToBase64(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(key, enc).apply()
    }

    fun getEncryptedString(key: String): String {
        val enc = prefs.getString(key, null) ?: return ""
        return decryptFromBase64(enc)?.let { String(it, Charsets.UTF_8) } ?: ""
    }

    fun putPlainPref(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun getPlainPref(key: String, default: String = ""): String =
        prefs.getString(key, default) ?: default

    fun putPlainBool(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    fun getPlainBool(key: String, default: Boolean): Boolean =
        prefs.getBoolean(key, default)

    companion object {
        private const val PREFS_NAME = "cpf_sign_secure_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "cpf_sign_master_aes_gcm"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
