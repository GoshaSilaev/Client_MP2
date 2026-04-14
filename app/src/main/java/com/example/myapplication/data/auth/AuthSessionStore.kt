package com.example.myapplication.data.auth

import com.example.myapplication.model.UserProfile

interface AuthSessionStore {
    suspend fun loadActiveSession(): UserProfile?
    suspend fun saveActiveSession(user: UserProfile, token: String)
    suspend fun clearActiveSession()
    fun getToken(): String?
}
