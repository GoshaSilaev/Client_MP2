package com.example.myapplication.data.userprofile

import com.example.myapplication.model.UserProfile

interface UserProfilesRepository {
    suspend fun getById(userId: String): UserProfile?
    suspend fun getByEmail(email: String): UserProfile?
    suspend fun upsertProfile(profile: UserProfile)
}
