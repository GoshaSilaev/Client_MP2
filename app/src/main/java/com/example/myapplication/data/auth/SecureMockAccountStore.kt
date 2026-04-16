package com.example.myapplication.data.auth

import android.content.Context
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject

class SecureMockAccountStore(context: Context) : MockAccountStore {

    private val sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secure_mock_accounts_prefs",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    override suspend fun getAccount(email: String): MockAuthAccount? {
        val normalizedEmail = email.trim().lowercase()
        val raw = sharedPreferences.getString(accountKey(normalizedEmail), null) ?: return null
        val json = JSONObject(raw)
        return MockAuthAccount(
            userId = json.getString("userId"),
            email = json.getString("email"),
            password = json.getString("password")
        )
    }

    override suspend fun saveAccount(account: MockAuthAccount) {
        val normalizedEmail = account.email.trim().lowercase()
        val normalizedAccount = account.copy(email = normalizedEmail)
        sharedPreferences.edit(commit = true) {
            putString(
                accountKey(normalizedEmail),
                JSONObject()
                    .put("userId", normalizedAccount.userId)
                    .put("email", normalizedAccount.email)
                    .put("password", normalizedAccount.password)
                    .toString()
            )
        }
    }

    override suspend fun deleteAccount(email: String) {
        val normalizedEmail = email.trim().lowercase()
        sharedPreferences.edit(commit = true) {
            remove(accountKey(normalizedEmail))
        }
    }

    private fun accountKey(email: String): String = "account::$email"
}
