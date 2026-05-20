@file:Suppress("DEPRECATION")

package com.example.myapplication.data.auth

import android.content.Context
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.myapplication.model.UserProfile

class SecureSessionStore(context: Context) : AuthSessionStore {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secure_session_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    override suspend fun loadActiveSession(): UserProfile? {
        val id = sharedPreferences.getString("user_id", null)
        val email = sharedPreferences.getString("user_email", null)
        if (id != null && email != null) {
            val timestamp = sharedPreferences.getLong("last_sync_timestamp", -1L)
            return UserProfile(
                id = id,
                email = email,
                lastSyncTimestamp = if (timestamp != -1L) timestamp else null
            )
        }
        return null
    }

    override suspend fun saveActiveSession(user: UserProfile, token: String) {
        sharedPreferences.edit(commit = true) {
            putString("user_id", user.id)
            putString("user_email", user.email)
            if (user.lastSyncTimestamp != null) {
                putLong("last_sync_timestamp", user.lastSyncTimestamp)
            } else {
                remove("last_sync_timestamp")
            }
            putString("auth_token", token)
        }
    }

    override suspend fun clearActiveSession() {
        sharedPreferences.edit(commit = true) {
            clear()
        }
    }

    override fun getToken(): String? {
        return sharedPreferences.getString("auth_token", null)
    }
}
