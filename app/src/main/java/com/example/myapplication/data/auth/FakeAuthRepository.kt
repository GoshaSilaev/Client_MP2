package com.example.myapplication.data.auth

import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking

class FakeAuthRepository(
    private val sessionStore: AuthSessionStore,
    private val userProfilesRepository: UserProfilesRepository
) : AuthRepository {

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
        runBlocking {
            runCatching { userProfilesRepository.upsertProfile(demoUser) }
        }

        val restoredUser = runBlocking {
            runCatching { sessionStore.loadActiveSession() }.getOrNull()
        }
        if (restoredUser != null) {
            userProfiles[restoredUser.email] = restoredUser
            if (!userPasswords.containsKey(restoredUser.email)) {
                userPasswords[restoredUser.email] = "123456"
            }
            runBlocking {
                runCatching { userProfilesRepository.upsertProfile(restoredUser) }
            }
            _currentUser.value = restoredUser
        }
    }

    override suspend fun hasActiveSession(): Boolean {
        delay(450)
        val existing = _currentUser.value
        if (existing != null) return true

        val restoredUser = sessionStore.loadActiveSession()
        if (restoredUser != null) {
            userProfiles[restoredUser.email] = restoredUser
            userProfilesRepository.upsertProfile(restoredUser)
            _currentUser.value = restoredUser
            return true
        }
        return false
    }

    override suspend fun continueAsGuest(): Result<UserProfile> {
        delay(250)
        val guest = GuestSession.profile()
        _currentUser.value = guest
        sessionStore.saveActiveSession(guest, GuestSession.TOKEN)
        userProfilesRepository.upsertProfile(guest)
        return Result.success(guest)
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
                sessionStore.saveActiveSession(user, "fake_jwt_token_123")
                userProfilesRepository.upsertProfile(user)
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
                sessionStore.saveActiveSession(user, "fake_jwt_token_123")
                userProfilesRepository.upsertProfile(user)
                Result.success(user)
            }
        }
    }

    override suspend fun updateCurrentUserProfile(user: UserProfile) {
        val normalizedEmail = user.email.trim().lowercase()
        val current = _currentUser.value ?: throw IllegalStateException("Активная сессия не найдена")
        val previousEmail = current.email.trim().lowercase()

        val updatedUser = user.copy(email = normalizedEmail)
        if (previousEmail != normalizedEmail) {
            val password = userPasswords.remove(previousEmail)
            if (password != null) {
                userPasswords[normalizedEmail] = password
            }
            userProfiles.remove(previousEmail)
        }

        userProfiles[normalizedEmail] = updatedUser
        _currentUser.value = updatedUser
        val currentToken = sessionStore.getToken()
            ?.takeUnless { token -> token == GuestSession.TOKEN }
            ?: "fake_jwt_token_123"
        sessionStore.saveActiveSession(updatedUser, currentToken)
        userProfilesRepository.upsertProfile(updatedUser)
    }

    override suspend fun logout() {
        delay(300)
        sessionStore.clearActiveSession()
        _currentUser.value = null
    }
}
