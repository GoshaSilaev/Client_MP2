package com.example.myapplication.data.sync

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.userprofile.UserProfilesRepository
import kotlinx.coroutines.delay

class FakeSyncRepository(
    private val authRepository: AuthRepository,
    private val userProfilesRepository: UserProfilesRepository
) : SyncRepository {
    override suspend fun syncAll(): Result<Unit> {
        return runCatching {
            // Simulate network delay
            delay(1500)

            val currentUser = authRepository.currentUser.value
                ?: throw IllegalStateException("Активная сессия не найдена")
            check(!GuestSession.isGuest(currentUser)) {
                "Гостевой режим не поддерживает sync"
            }

            val now = System.currentTimeMillis()
            val updatedUser = currentUser.copy(lastSyncTimestamp = now)

            userProfilesRepository.upsertProfile(updatedUser)
            authRepository.updateCurrentUserProfile(updatedUser)
        }
    }
}
