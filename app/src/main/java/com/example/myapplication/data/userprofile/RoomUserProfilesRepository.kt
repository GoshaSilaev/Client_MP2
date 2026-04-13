package com.example.myapplication.data.userprofile

import com.example.myapplication.data.local.db.dao.UserProfileDao
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.delay

class RoomUserProfilesRepository(
    private val userProfileDao: UserProfileDao
) : UserProfilesRepository {

    override suspend fun getById(userId: String): UserProfile? {
        delay(120)
        return userProfileDao.getById(userId)?.toDomain()
    }

    override suspend fun getByEmail(email: String): UserProfile? {
        delay(120)
        return userProfileDao.getByEmail(email.trim().lowercase())?.toDomain()
    }

    override suspend fun upsertProfile(profile: UserProfile) {
        delay(120)
        userProfileDao.upsert(
            profile.copy(email = profile.email.trim().lowercase()).toEntity()
        )
    }
}
