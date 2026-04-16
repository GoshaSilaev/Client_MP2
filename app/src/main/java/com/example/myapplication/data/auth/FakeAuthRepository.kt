package com.example.myapplication.data.auth

import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking

class FakeAuthRepository(
    private val sessionStore: AuthSessionStore,
    private val mockAccountStore: MockAccountStore,
    private val userProfilesRepository: UserProfilesRepository
) : AuthRepository {

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser

    init {
        val demoUser = UserProfile(
            id = "demo-user-1",
            email = "demo@route.app",
            lastSyncTimestamp = null
        )
        runBlocking {
            runCatching {
                mockAccountStore.saveAccount(
                    MockAuthAccount(
                        userId = demoUser.id,
                        email = demoUser.email,
                        password = "123456"
                    )
                )
            }
            runCatching { userProfilesRepository.upsertProfile(demoUser) }
        }

        val restoredUser = runBlocking {
            runCatching { sessionStore.loadActiveSession() }.getOrNull()
        }
        if (restoredUser != null) {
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
        val storedAccount = mockAccountStore.getAccount(normalizedEmail)

        return when {
            normalizedEmail.isBlank() || password.isBlank() ->
                Result.failure(IllegalArgumentException("Email и пароль обязательны"))

            storedAccount == null ->
                Result.failure(IllegalStateException("Пользователь не найден"))

            storedAccount.password != password ->
                Result.failure(IllegalArgumentException("Неверный пароль"))

            else -> {
                val user = userProfilesRepository.getById(storedAccount.userId)
                    ?: userProfilesRepository.getByEmail(normalizedEmail)
                    ?: UserProfile(
                        id = storedAccount.userId,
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

            mockAccountStore.getAccount(normalizedEmail) != null ->
                Result.failure(IllegalStateException("Пользователь уже существует"))

            else -> {
                val user = UserProfile(
                    id = "user-${System.currentTimeMillis()}",
                    email = normalizedEmail
                )
                mockAccountStore.saveAccount(
                    MockAuthAccount(
                        userId = user.id,
                        email = user.email,
                        password = password
                    )
                )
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
        val account = mockAccountStore.getAccount(previousEmail)
        if (previousEmail != normalizedEmail && account != null) {
            check(mockAccountStore.getAccount(normalizedEmail) == null) {
                "Пользователь с таким email уже существует"
            }
            mockAccountStore.deleteAccount(previousEmail)
            mockAccountStore.saveAccount(
                account.copy(
                    userId = updatedUser.id,
                    email = normalizedEmail
                )
            )
        }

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
