package com.example.myapplication.data.auth

import com.example.myapplication.data.remote.api.AuthApi
import com.example.myapplication.data.remote.dto.LoginRequestDto
import com.example.myapplication.data.remote.dto.RegisterRequestDto
import com.example.myapplication.data.remote.toDomain
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking

class BackendAuthRepository(
    private val authApi: AuthApi,
    private val sessionStore: AuthSessionStore,
    private val userProfilesRepository: UserProfilesRepository
) : AuthRepository {

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser

    init {
        val restoredUser = runBlocking {
            runCatching { sessionStore.loadActiveSession() }.getOrNull()
        }
        if (restoredUser != null) {
            _currentUser.value = restoredUser
            runBlocking {
                runCatching { userProfilesRepository.upsertProfile(restoredUser) }
            }
        }
    }

    override suspend fun hasActiveSession(): Boolean {
        val restoredUser = _currentUser.value ?: sessionStore.loadActiveSession()
        if (restoredUser == null) return false

        _currentUser.value = restoredUser
        userProfilesRepository.upsertProfile(restoredUser)
        if (GuestSession.isGuest(restoredUser)) return true

        val refreshed = runCatching {
            authApi.getProfile().toDomain(lastSyncTimestamp = restoredUser.lastSyncTimestamp)
        }.getOrNull()

        if (refreshed != null) {
            val token = sessionStore.getToken().orEmpty()
            _currentUser.value = refreshed
            userProfilesRepository.upsertProfile(refreshed)
            if (token.isNotBlank()) {
                sessionStore.saveActiveSession(refreshed, token)
            }
        }

        return true
    }

    override suspend fun continueAsGuest(): Result<UserProfile> {
        val guest = GuestSession.profile()
        _currentUser.value = guest
        sessionStore.saveActiveSession(guest, GuestSession.TOKEN)
        userProfilesRepository.upsertProfile(guest)
        return Result.success(guest)
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> {
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Email и пароль обязательны"))
        }

        return runCatching {
            val response = authApi.login(LoginRequestDto(normalizedEmail, password))
            val user = response.user.toDomain()
            _currentUser.value = user
            sessionStore.saveActiveSession(user, response.accessToken)
            userProfilesRepository.upsertProfile(user)
            user
        }
    }

    override suspend fun register(email: String, password: String): Result<UserProfile> {
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Email и пароль обязательны"))
        }

        return runCatching {
            val response = authApi.register(RegisterRequestDto(normalizedEmail, password))
            val user = response.user.toDomain()
            _currentUser.value = user
            sessionStore.saveActiveSession(user, response.accessToken)
            userProfilesRepository.upsertProfile(user)
            user
        }
    }

    override suspend fun updateCurrentUserProfile(user: UserProfile) {
        val normalizedUser = user.copy(email = user.email.trim().lowercase())
        _currentUser.value = normalizedUser
        val token = sessionStore.getToken().orEmpty()
        sessionStore.saveActiveSession(normalizedUser, token)
        userProfilesRepository.upsertProfile(normalizedUser)
    }

    override suspend fun logout() {
        sessionStore.clearActiveSession()
        _currentUser.value = null
    }
}
