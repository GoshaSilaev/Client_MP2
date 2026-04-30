package com.example.myapplication.data.auth

import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FakeAuthRepositoryTest {

    @Test
    fun `constructor does not synchronously restore active session`() = runTest {
        val restored = UserProfile("user-1", "restored@test.app")
        val sessionStore = InMemoryAuthSessionStore(currentUser = restored, token = "fake_jwt_token_123")
        val repository = FakeAuthRepository(
            sessionStore = sessionStore,
            mockAccountStore = InMemoryMockAccountStore(),
            userProfilesRepository = InMemoryUserProfilesRepository()
        )

        assertEquals(0, sessionStore.loadCalls)
        assertNull(repository.currentUser.value)

        assertTrue(repository.hasActiveSession())
        assertEquals(1, sessionStore.loadCalls)
        assertEquals(restored, repository.currentUser.value)
    }

    @Test
    fun `demo account login is available after lazy seed`() = runTest {
        val repository = FakeAuthRepository(
            sessionStore = InMemoryAuthSessionStore(),
            mockAccountStore = InMemoryMockAccountStore(),
            userProfilesRepository = InMemoryUserProfilesRepository()
        )

        val user = repository.login(
            email = "demo@route.app",
            password = "123456"
        ).getOrThrow()

        assertEquals("demo-user-1", user.id)
        assertEquals("demo@route.app", user.email)
    }

    @Test
    fun `register persists mock account and login survives repository recreation`() = runTest {
        val sessionStore = InMemoryAuthSessionStore()
        val accountStore = InMemoryMockAccountStore()
        val userProfilesRepository = InMemoryUserProfilesRepository()

        val firstRepository = FakeAuthRepository(
            sessionStore = sessionStore,
            mockAccountStore = accountStore,
            userProfilesRepository = userProfilesRepository
        )

        val registeredUser = firstRepository.register(
            email = "user@test.app",
            password = "secret"
        ).getOrThrow()
        firstRepository.logout()

        val recreatedRepository = FakeAuthRepository(
            sessionStore = sessionStore,
            mockAccountStore = accountStore,
            userProfilesRepository = userProfilesRepository
        )

        val loggedInUser = recreatedRepository.login(
            email = "user@test.app",
            password = "secret"
        ).getOrThrow()

        assertEquals(registeredUser.id, loggedInUser.id)
        assertEquals("user@test.app", loggedInUser.email)
        assertEquals(loggedInUser, recreatedRepository.currentUser.value)
    }

    @Test
    fun `login restores account identity even when profile table lost user row`() = runTest {
        val sessionStore = InMemoryAuthSessionStore()
        val accountStore = InMemoryMockAccountStore()
        val userProfilesRepository = InMemoryUserProfilesRepository()

        val repository = FakeAuthRepository(
            sessionStore = sessionStore,
            mockAccountStore = accountStore,
            userProfilesRepository = userProfilesRepository
        )

        val registeredUser = repository.register(
            email = "lost@test.app",
            password = "secret"
        ).getOrThrow()
        userProfilesRepository.removeById(registeredUser.id)
        repository.logout()

        val loggedInUser = repository.login(
            email = "lost@test.app",
            password = "secret"
        ).getOrThrow()

        assertEquals(registeredUser.id, loggedInUser.id)
        assertNotNull(userProfilesRepository.getById(registeredUser.id))
    }

    @Test
    fun `login fails after logout when password wrong`() = runTest {
        val repository = FakeAuthRepository(
            sessionStore = InMemoryAuthSessionStore(),
            mockAccountStore = InMemoryMockAccountStore(),
            userProfilesRepository = InMemoryUserProfilesRepository()
        )

        repository.register(
            email = "user@test.app",
            password = "secret"
        ).getOrThrow()
        repository.logout()

        val result = repository.login(
            email = "user@test.app",
            password = "wrong"
        )

        assertTrue(result.isFailure)
        assertFalse(repository.hasActiveSession())
    }

    private class InMemoryAuthSessionStore(
        private var currentUser: UserProfile? = null,
        private var token: String? = null
    ) : AuthSessionStore {
        var loadCalls = 0
            private set

        override suspend fun loadActiveSession(): UserProfile? {
            loadCalls += 1
            return currentUser
        }

        override suspend fun saveActiveSession(user: UserProfile, token: String) {
            currentUser = user
            this.token = token
        }

        override suspend fun clearActiveSession() {
            currentUser = null
            token = null
        }

        override fun getToken(): String? = token
    }

    private class InMemoryMockAccountStore : MockAccountStore {
        private val accounts = mutableMapOf<String, MockAuthAccount>()

        override suspend fun getAccount(email: String): MockAuthAccount? {
            return accounts[email.trim().lowercase()]
        }

        override suspend fun saveAccount(account: MockAuthAccount) {
            accounts[account.email.trim().lowercase()] = account.copy(
                email = account.email.trim().lowercase()
            )
        }

        override suspend fun deleteAccount(email: String) {
            accounts.remove(email.trim().lowercase())
        }
    }

    private class InMemoryUserProfilesRepository : UserProfilesRepository {
        private val items = mutableMapOf<String, UserProfile>()

        override suspend fun getById(userId: String): UserProfile? = items[userId]

        override suspend fun getByEmail(email: String): UserProfile? {
            val normalizedEmail = email.trim().lowercase()
            return items.values.firstOrNull { profile -> profile.email == normalizedEmail }
        }

        override suspend fun upsertProfile(profile: UserProfile) {
            items[profile.id] = profile.copy(email = profile.email.trim().lowercase())
        }

        suspend fun removeById(userId: String) {
            items.remove(userId)
        }
    }
}
