package com.example.myapplication.data.auth

import com.example.myapplication.model.UserProfile

object GuestSession {
    const val USER_ID = "guest-local"
    private const val EMAIL = "guest@route.app"
    const val TOKEN = "guest-local-token"
    const val DISPLAY_NAME = "Гостевой режим"

    fun profile(): UserProfile {
        return UserProfile(
            id = USER_ID,
            email = EMAIL,
            lastSyncTimestamp = null
        )
    }

    fun isGuest(user: UserProfile?): Boolean {
        return user?.id == USER_ID
    }

    fun displayEmail(user: UserProfile?): String {
        return if (isGuest(user)) DISPLAY_NAME else user?.email.orEmpty()
    }
}
