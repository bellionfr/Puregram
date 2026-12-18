package com.example.custom.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Stores sensitive Puregram secrets (PIN hash + salt, Telegram API credentials)
 * using PBKDF2-HMAC-SHA256 and Android Keystore AES-256-GCM encryption.
 */
class SecureVault(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val random = SecureRandom()

    fun setPin(pin: String) {
        require(pin.length in 4..8) { "PIN uzunligi 4 dan 8 gacha bo'lishi kerak" }
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val derived = derivePinHash(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(derived, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expected = Base64.decode(hashB64, Base64.NO_WRAP)
        val actual = derivePinHash(pin, salt)
        return MessageDigest.isEqual(expected, actual)
    }

    fun hasPin(): Boolean =
        !prefs.getString(KEY_PIN_SALT, null).isNullOrEmpty() &&
            !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty()

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
    }

    fun saveApiCredentials(apiId: Int, apiHash: String) {
        val encryptedId = encryptText(apiId.toString())
        val encryptedHash = encryptText(apiHash.trim())
        prefs.edit()
            .putString(KEY_API_ID_ENC, encryptedId)
            .putString(KEY_API_HASH_ENC, encryptedHash)
            .apply()
    }

    fun getApiCredentials(): Pair<Int, String>? {
        val encId = prefs.getString(KEY_API_ID_ENC, null) ?: return null
        val encHash = prefs.getString(KEY_API_HASH_ENC, null) ?: return null
        val idStr = decryptText(encId)?.toIntOrNull() ?: return null
        val hash = decryptText(encHash).orEmpty()
        if (idStr <= 0 || hash.isBlank()) return null
        return idStr to hash
    }

    fun clearApiCredentials() {
        prefs.edit()
            .remove(KEY_API_ID_ENC)
            .remove(KEY_API_HASH_ENC)
            .apply()
    }

    private fun derivePinHash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec)
            .encoded
    }

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptText(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptText(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEYSTORE_ALIAS = "puregram_vault_aes_key"
        const val PREFS_NAME = "puregram_secure_vault"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_API_ID_ENC = "api_id_enc"
        const val KEY_API_HASH_ENC = "api_hash_enc"
        const val PBKDF2_ITERATIONS = 120_000
    }
}
