package com.example.myapplication.data.auth

import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeAuthRepository : AuthRepository {

    private val userPasswords = mutableMapOf<String, String>()
    private val userProfiles = mutableMapOf<String, UserProfile>()

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser

    init {
        val demoUser = UserProfile(
            id = "demo-user-1",
            email = "demo@route.app",
            lastSyncTimestamp = null
        )
        userPasswords[demoUser.email] = "123456"
        userProfiles[demoUser.email] = demoUser
    }

    override suspend fun hasActiveSession(): Boolean {
        delay(700)
        return _currentUser.value != null
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> {
        delay(800)

        val normalizedEmail = email.trim().lowercase()
        val storedPassword = userPasswords[normalizedEmail]

        return when {
            normalizedEmail.isBlank() || password.isBlank() ->
                Result.failure(IllegalArgumentException("Email и пароль обязательны"))

            storedPassword == null ->
                Result.failure(IllegalStateException("Пользователь не найден"))

            storedPassword != password ->
                Result.failure(IllegalArgumentException("Неверный пароль"))

            else -> {
                val user = userProfiles[normalizedEmail]
                    ?: UserProfile(
                        id = "user-${System.currentTimeMillis()}",
                        email = normalizedEmail
                    )
                _currentUser.value = user
                Result.success(user)
            }
        }
    }

    override suspend fun register(email: String, password: String): Result<UserProfile> {
        delay(900)

        val normalizedEmail = email.trim().lowercase()

        return when {
            normalizedEmail.isBlank() || password.isBlank() ->
                Result.failure(IllegalArgumentException("Email и пароль обязательны"))

            userPasswords.containsKey(normalizedEmail) ->
                Result.failure(IllegalStateException("Пользователь уже существует"))

            else -> {
                val user = UserProfile(
                    id = "user-${System.currentTimeMillis()}",
                    email = normalizedEmail
                )
                userPasswords[normalizedEmail] = password
                userProfiles[normalizedEmail] = user
                _currentUser.value = user
                Result.success(user)
            }
        }
    }

    override suspend fun logout() {
        delay(300)
        _currentUser.value = null
    }
}
