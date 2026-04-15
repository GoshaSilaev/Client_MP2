package com.example.myapplication.data.auth

import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeAuthRepositoryTest {

    @Test
    fun `register normalizes email and persists session`() = runTest {
        val sessionStore = InMemorySessionStore()
        val userProfilesRepository = InMemoryUserProfilesRepository()
        val repository = FakeAuthRepository(sessionStore, userProfilesRepository)

        val result = repository.register(email = "NEW@MAIL.COM", password = "123456")

        assertTrue(result.isSuccess)
        val user = result.getOrThrow()
        assertEquals("new@mail.com", user.email)
        assertEquals(user, repository.currentUser.value)
        assertEquals("fake_jwt_token_123", sessionStore.getToken())
        assertEquals(user, sessionStore.savedUser)
        assertEquals(user, userProfilesRepository.getByEmail("new@mail.com"))
    }

    @Test
    fun `login with wrong password returns failure`() = runTest {
        val sessionStore = InMemorySessionStore()
        val userProfilesRepository = InMemoryUserProfilesRepository()
        val repository = FakeAuthRepository(sessionStore, userProfilesRepository)

        val result = repository.login(email = "demo@route.app", password = "wrong")

        assertTrue(result.isFailure)
        assertNull(repository.currentUser.value)
        assertNull(sessionStore.savedUser)
    }

    @Test
    fun `hasActiveSession restores user from session store`() = runTest {
        val restoredUser = UserProfile(id = "restored-id", email = "restored@mail.com")
        val sessionStore = SequencedSessionStore(
            sequence = mutableListOf(null, restoredUser),
            initialToken = "restored-token"
        )
        val userProfilesRepository = InMemoryUserProfilesRepository()
        val repository = FakeAuthRepository(sessionStore, userProfilesRepository)

        val hasSession = repository.hasActiveSession()

        assertTrue(hasSession)
        assertEquals(restoredUser, repository.currentUser.value)
        assertEquals(restoredUser, userProfilesRepository.getByEmail("restored@mail.com"))
    }

    @Test
    fun `updateCurrentUserProfile keeps token and normalizes new email`() = runTest {
        val sessionStore = InMemorySessionStore()
        val userProfilesRepository = InMemoryUserProfilesRepository()
        val repository = FakeAuthRepository(sessionStore, userProfilesRepository)
        val loggedInUser = repository.login(email = "demo@route.app", password = "123456").getOrThrow()

        repository.updateCurrentUserProfile(loggedInUser.copy(email = "NEW_EMAIL@MAIL.COM"))

        val currentUser = repository.currentUser.value
        assertEquals("new_email@mail.com", currentUser?.email)
        assertEquals("fake_jwt_token_123", sessionStore.getToken())
        assertEquals(currentUser, sessionStore.savedUser)
        assertEquals(currentUser, userProfilesRepository.getByEmail("new_email@mail.com"))
    }

    @Test
    fun `logout clears active session and current user`() = runTest {
        val sessionStore = InMemorySessionStore()
        val userProfilesRepository = InMemoryUserProfilesRepository()
        val repository = FakeAuthRepository(sessionStore, userProfilesRepository)

        repository.login(email = "demo@route.app", password = "123456")
        repository.logout()

        assertNull(repository.currentUser.value)
        assertNull(sessionStore.savedUser)
        assertNull(sessionStore.getToken())
    }

    private class InMemorySessionStore : AuthSessionStore {
        var savedUser: UserProfile? = null
        private var token: String? = null

        override suspend fun loadActiveSession(): UserProfile? = savedUser

        override suspend fun saveActiveSession(user: UserProfile, token: String) {
            savedUser = user
            this.token = token
        }

        override suspend fun clearActiveSession() {
            savedUser = null
            token = null
        }

        override fun getToken(): String? = token
    }

    private class SequencedSessionStore(
        private val sequence: MutableList<UserProfile?>,
        initialToken: String? = null
    ) : AuthSessionStore {
        var savedUser: UserProfile? = null
        private var token: String? = initialToken

        override suspend fun loadActiveSession(): UserProfile? {
            if (sequence.isEmpty()) return savedUser
            return sequence.removeAt(0)
        }

        override suspend fun saveActiveSession(user: UserProfile, token: String) {
            savedUser = user
            this.token = token
        }

        override suspend fun clearActiveSession() {
            savedUser = null
            token = null
        }

        override fun getToken(): String? = token
    }

    private class InMemoryUserProfilesRepository : UserProfilesRepository {
        private val byId = mutableMapOf<String, UserProfile>()
        private val byEmail = mutableMapOf<String, UserProfile>()

        override suspend fun getById(userId: String): UserProfile? = byId[userId]

        override suspend fun getByEmail(email: String): UserProfile? = byEmail[email.trim().lowercase()]

        override suspend fun upsertProfile(profile: UserProfile) {
            val normalized = profile.copy(email = profile.email.trim().lowercase())
            byId[normalized.id] = normalized
            byEmail[normalized.email] = normalized
        }
    }
}
