package com.example.myapplication.data.auth

import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val currentUser: StateFlow<UserProfile?>

    suspend fun hasActiveSession(): Boolean
    suspend fun continueAsGuest(): Result<UserProfile>
    suspend fun login(email: String, password: String): Result<UserProfile>
    suspend fun register(email: String, password: String): Result<UserProfile>
    suspend fun updateCurrentUserProfile(user: UserProfile)
    suspend fun logout()
}
