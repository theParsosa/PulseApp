package com.pulse.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.aiDataStore by preferencesDataStore(name = "pulse_ai_keystore_prefs")

class AiKeyStore(
    private val context: Context,
) {
    private object Keys {
        val ENCRYPTED_API_KEY = stringPreferencesKey("encrypted_api_key")
        val PROVIDER_CONFIG = stringPreferencesKey("provider_config_json")
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val providerConfig: Flow<AiProviderConfig> = context.aiDataStore.data.map { prefs ->
        prefs[Keys.PROVIDER_CONFIG]?.let { raw ->
            runCatching { json.decodeFromString<AiProviderConfig>(raw) }.getOrNull()
        } ?: AiProviderConfig()
    }

    fun hasApiKey(): Flow<Boolean> = context.aiDataStore.data.map { prefs ->
        !prefs[Keys.ENCRYPTED_API_KEY].isNullOrBlank()
    }

    suspend fun saveProviderConfig(config: AiProviderConfig) {
        val encoded = json.encodeToString(config)
        context.aiDataStore.edit { it[Keys.PROVIDER_CONFIG] = encoded }
    }

    suspend fun saveApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
        context.aiDataStore.edit { it[Keys.ENCRYPTED_API_KEY] = encoded }
    }

    suspend fun readApiKey(): String? {
        val encoded = context.aiDataStore.data.first()[Keys.ENCRYPTED_API_KEY] ?: return null
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    suspend fun clearApiKey() {
        context.aiDataStore.edit { it.remove(Keys.ENCRYPTED_API_KEY) }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "pulse_byok_ai_key_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
