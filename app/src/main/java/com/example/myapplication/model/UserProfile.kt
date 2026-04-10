package com.example.myapplication.model

data class UserProfile(
    val id: String,
    val email: String,
    val lastSyncTimestamp: Long? = null
)
