package com.example.myapplication.data.userprofile

import com.example.myapplication.data.local.db.dao.UserProfileDao
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.model.UserProfile

class RoomUserProfilesRepository(
    private val userProfileDao: UserProfileDao
) : UserProfilesRepository {

    override suspend fun getById(userId: String): UserProfile? {
        return userProfileDao.getById(userId)?.toDomain()
    }

    override suspend fun getByEmail(email: String): UserProfile? {
        return userProfileDao.getByEmail(email.trim().lowercase())?.toDomain()
    }

    override suspend fun upsertProfile(profile: UserProfile) {
        userProfileDao.upsert(
            profile.copy(email = profile.email.trim().lowercase()).toEntity()
        )
    }
}
