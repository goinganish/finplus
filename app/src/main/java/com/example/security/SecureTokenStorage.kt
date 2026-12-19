package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore (AES-256-GCM) storage for sensitive local tokens.
 * Prevents plaintext secrets from being persisted in SharedPreferences XML files.
 */
object SecureTokenStorage {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "finpulse_token_aes_gcm_key_v1"
    private const val PREFS_NAME = "finpulse_secure_tokens"
    private const val KEY_ENC_GITHUB_TOKEN = "enc_github_read_token"
    private const val LEGACY_PREFS_NAME = "finpulse_update_prefs"
    private const val LEGACY_KEY_GITHUB_TOKEN = "github_read_token"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val GCM_IV_LENGTH_BYTES = 12

    fun saveGitHubToken(context: Context, rawToken: String) {
        val appContext = context.applicationContext
        scrubLegacyPlaintextToken(appContext)
        val clean = rawToken.trim()
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_ENC_GITHUB_TOKEN).commit()
            return
        }
        val encrypted = encrypt(clean)
        if (encrypted != null) {
            prefs.edit().putString(KEY_ENC_GITHUB_TOKEN, encrypted).commit()
        } else {
            // Fail closed: never fall back to plaintext storage on Keystore failure
            prefs.edit().remove(KEY_ENC_GITHUB_TOKEN).commit()
        }
    }

    fun getGitHubToken(context: Context): String {
        val appContext = context.applicationContext
        migrateLegacyPlaintextIfPresent(appContext)
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encoded = prefs.getString(KEY_ENC_GITHUB_TOKEN, null) ?: return ""
        return decrypt(encoded)?.trim().orEmpty()
    }

    fun clearAll(context: Context) {
        val appContext = context.applicationContext
        scrubLegacyPlaintextToken(appContext)
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private fun migrateLegacyPlaintextIfPresent(context: Context) {
        val legacyPrefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyToken = legacyPrefs.getString(LEGACY_KEY_GITHUB_TOKEN, null)?.trim()
        if (!legacyToken.isNullOrEmpty()) {
            val encrypted = encrypt(legacyToken)
            if (encrypted != null) {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_ENC_GITHUB_TOKEN, encrypted)
                    .commit()
            }
            legacyPrefs.edit().remove(LEGACY_KEY_GITHUB_TOKEN).commit()
        } else if (legacyPrefs.contains(LEGACY_KEY_GITHUB_TOKEN)) {
            legacyPrefs.edit().remove(LEGACY_KEY_GITHUB_TOKEN).commit()
        }
    }

    private fun scrubLegacyPlaintextToken(context: Context) {
        val legacyPrefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        if (legacyPrefs.contains(LEGACY_KEY_GITHUB_TOKEN)) {
            legacyPrefs.edit().remove(LEGACY_KEY_GITHUB_TOKEN).commit()
        }
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return@runCatching existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        generator.generateKey()
    }.getOrNull()

    private fun encrypt(plaintext: String): String? = runCatching {
        val secretKey = getOrCreateKey() ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(encoded: String): String? = runCatching {
        val secretKey = getOrCreateKey() ?: return null
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= GCM_IV_LENGTH_BYTES) return null
        val iv = combined.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val ciphertext = combined.copyOfRange(GCM_IV_LENGTH_BYTES, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }.getOrNull()
}
