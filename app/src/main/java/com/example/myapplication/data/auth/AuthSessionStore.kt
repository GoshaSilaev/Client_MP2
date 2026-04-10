package com.example.myapplication.data.auth

import android.content.Context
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

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_session")

class AuthSessionStore(
    context: Context
) {

    private val dataStore = context.applicationContext.authDataStore

    suspend fun loadActiveSession(): UserProfile? {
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

    suspend fun saveActiveSession(user: UserProfile) {
        dataStore.edit { preferences ->
            preferences[USER_ID] = user.id
            preferences[EMAIL] = user.email
            user.lastSyncTimestamp?.let { timestamp ->
                preferences[LAST_SYNC_TIMESTAMP] = timestamp
            } ?: preferences.remove(LAST_SYNC_TIMESTAMP)
        }
    }

    suspend fun clearActiveSession() {
        dataStore.edit { preferences ->
            preferences.remove(USER_ID)
            preferences.remove(EMAIL)
            preferences.remove(LAST_SYNC_TIMESTAMP)
        }
    }

    private companion object {
        val USER_ID = stringPreferencesKey("user_id")
        val EMAIL = stringPreferencesKey("email")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
    }
}
