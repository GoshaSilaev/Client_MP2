package com.example.myapplication.data.auth

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_session")

class AuthSessionStore(
    context: Context
) {

    private val appContext = context.applicationContext
    private val dataStore = appContext.authDataStore
    private val securePreferences: SharedPreferences =
        appContext.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun loadActiveSession(): UserProfile? {
        val secure = runCatching { loadSecureSession() }.getOrElse {
            clearSecureSession()
            null
        }
        if (secure != null) return secure

        val legacy = loadLegacySession()
        if (legacy != null) {
            runCatching { saveActiveSession(legacy) }
            clearLegacySession()
        }
        return legacy
    }

    suspend fun saveActiveSession(user: UserProfile) {
        saveSecureSession(user)
        clearLegacySession()
    }

    suspend fun clearActiveSession() {
        clearSecureSession()
        clearLegacySession()
    }

    private suspend fun loadLegacySession(): UserProfile? {
        return dataStore.data
            .catch { error ->
                if (error is IOException) emit(emptyPreferences()) else throw error
            }
            .map { preferences ->
                val id = preferences[USER_ID]
                val email = preferences[EMAIL]
                if (id == null || email == null) {
                    null
                } else {
                    UserProfile(
                        id = id,
                        email = email,
                        lastSyncTimestamp = preferences[LAST_SYNC_TIMESTAMP]
                    )
                }
            }
            .first()
    }

    private suspend fun clearLegacySession() {
        dataStore.edit { preferences ->
            preferences.remove(USER_ID)
            preferences.remove(EMAIL)
            preferences.remove(LAST_SYNC_TIMESTAMP)
        }
    }

    private fun loadSecureSession(): UserProfile? {
        val encryptedPayload = securePreferences.getString(ENCRYPTED_PAYLOAD, null)
            ?: return null
        val iv = securePreferences.getString(ENCRYPTED_IV, null)
            ?: return null

        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, Base64.decode(iv, Base64.NO_WRAP))
            )
        }
        val decrypted = cipher.doFinal(Base64.decode(encryptedPayload, Base64.NO_WRAP))
            .toString(StandardCharsets.UTF_8)
        return deserialize(decrypted)
    }

    private fun saveSecureSession(user: UserProfile) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        }
        val encrypted = cipher.doFinal(serialize(user).toByteArray(StandardCharsets.UTF_8))
        securePreferences.edit {
            putString(ENCRYPTED_PAYLOAD, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            putString(ENCRYPTED_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
        }
    }

    private fun clearSecureSession() {
        securePreferences.edit {
            remove(ENCRYPTED_PAYLOAD)
            remove(ENCRYPTED_IV)
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEY_STORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun serialize(user: UserProfile): String {
        val timestamp = user.lastSyncTimestamp?.toString().orEmpty()
        return listOf(user.id, user.email, timestamp).joinToString(SEPARATOR)
    }

    private fun deserialize(raw: String): UserProfile? {
        val parts = raw.split(SEPARATOR)
        if (parts.size < 3) return null
        val id = parts[0]
        val email = parts[1]
        if (id.isBlank() || email.isBlank()) return null

        return UserProfile(
            id = id,
            email = email,
            lastSyncTimestamp = parts[2].takeIf { it.isNotBlank() }?.toLongOrNull()
        )
    }

    private companion object {
        val USER_ID = stringPreferencesKey("user_id")
        val EMAIL = stringPreferencesKey("email")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")

        const val SECURE_PREFS_NAME = "auth_session_secure"
        const val ENCRYPTED_PAYLOAD = "encrypted_payload"
        const val ENCRYPTED_IV = "encrypted_iv"
        const val KEY_ALIAS = "route_planner_session_key"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH_BITS = 128
        const val SEPARATOR = "\n"
    }
}
