package com.example.myapplication.data.auth

import com.example.myapplication.data.remote.api.AuthApi
import com.example.myapplication.data.remote.dto.LoginRequestDto
import com.example.myapplication.data.remote.dto.RegisterRequestDto
import com.example.myapplication.data.remote.toDomain
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class BackendAuthRepository(
    private val authApi: AuthApi,
    private val sessionStore: AuthSessionStore,
    private val userProfilesRepository: UserProfilesRepository
) : AuthRepository {

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser

    override suspend fun hasActiveSession(): Boolean = withContext(Dispatchers.IO) {
        val restoredUser = _currentUser.value ?: sessionStore.loadActiveSession()
        if (restoredUser == null) return@withContext false

        _currentUser.value = restoredUser
        userProfilesRepository.upsertProfile(restoredUser)
        if (GuestSession.isGuest(restoredUser)) return@withContext true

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

        true
    }

    override suspend fun continueAsGuest(): Result<UserProfile> = withContext(Dispatchers.IO) {
        val guest = GuestSession.profile()
        _currentUser.value = guest
        sessionStore.saveActiveSession(guest, GuestSession.TOKEN)
        userProfilesRepository.upsertProfile(guest)
        Result.success(guest)
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail.isBlank() || password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Email и пароль обязательны"))
        }

        runCatching {
            val response = authApi.login(LoginRequestDto(normalizedEmail, password))
            val user = response.user.toDomain()
            _currentUser.value = user
            sessionStore.saveActiveSession(user, response.accessToken)
            userProfilesRepository.upsertProfile(user)
            user
        }
    }

    override suspend fun register(email: String, password: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail.isBlank() || password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Email и пароль обязательны"))
        }

        runCatching {
            val response = authApi.register(RegisterRequestDto(normalizedEmail, password))
            val user = response.user.toDomain()
            _currentUser.value = user
            sessionStore.saveActiveSession(user, response.accessToken)
            userProfilesRepository.upsertProfile(user)
            user
        }
    }

    override suspend fun updateCurrentUserProfile(user: UserProfile) = withContext(Dispatchers.IO) {
        val normalizedUser = user.copy(email = user.email.trim().lowercase())
        _currentUser.value = normalizedUser
        val token = sessionStore.getToken().orEmpty()
        sessionStore.saveActiveSession(normalizedUser, token)
        userProfilesRepository.upsertProfile(normalizedUser)
    }

    override suspend fun logout() = withContext(Dispatchers.IO) {
        sessionStore.clearActiveSession()
        _currentUser.value = null
    }
}
