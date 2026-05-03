package com.example.myapplication.data.auth

import com.example.myapplication.data.remote.api.AuthApi
import com.example.myapplication.data.remote.dto.AuthResponseDto
import com.example.myapplication.data.remote.dto.LoginRequestDto
import com.example.myapplication.data.remote.dto.RegisterRequestDto
import com.example.myapplication.data.remote.dto.UserProfileResponseDto
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class BackendAuthRepositoryTest {

    @Test
    fun `constructor does not synchronously load active session`() = runTest {
        val restored = UserProfile("user-1", "demo@route.app", lastSyncTimestamp = 100L)
        val sessionStore = FakeSessionStore(user = restored, storedToken = "jwt-1")
        val repository = BackendAuthRepository(
            authApi = FakeAuthApi(profileError = IllegalStateException("offline")),
            sessionStore = sessionStore,
            userProfilesRepository = FakeUserProfilesRepository()
        )

        assertEquals(0, sessionStore.loadCalls)
        assertNull(repository.currentUser.value)

        assertTrue(repository.hasActiveSession())
        assertEquals(1, sessionStore.loadCalls)
        assertEquals(restored, repository.currentUser.value)
    }

    @Test
    fun `login stores backend token and profile`() = runTest {
        val sessionStore = FakeSessionStore()
        val profilesRepository = FakeUserProfilesRepository()
        val repository = BackendAuthRepository(
            authApi = FakeAuthApi(
                loginResponse = AuthResponseDto(
                    accessToken = "jwt-1",
                    expiresInSeconds = 3600,
                    user = UserProfileResponseDto("user-1", "demo@route.app")
                )
            ),
            sessionStore = sessionStore,
            userProfilesRepository = profilesRepository
        )

        val result = repository.login(" Demo@Route.App ", "123456")

        assertTrue(result.isSuccess)
        assertEquals(UserProfile("user-1", "demo@route.app"), repository.currentUser.value)
        assertEquals("jwt-1", sessionStore.storedToken)
        assertEquals(UserProfile("user-1", "demo@route.app"), profilesRepository.savedProfile)
    }

    @Test
    fun `hasActiveSession keeps restored account user when backend profile is offline`() = runTest {
        val restored = UserProfile("user-1", "demo@route.app", lastSyncTimestamp = 100L)
        val sessionStore = FakeSessionStore(user = restored, storedToken = "jwt-1")
        val repository = BackendAuthRepository(
            authApi = FakeAuthApi(profileError = IllegalStateException("offline")),
            sessionStore = sessionStore,
            userProfilesRepository = FakeUserProfilesRepository()
        )

        assertTrue(repository.hasActiveSession())
        assertEquals(restored, repository.currentUser.value)
        assertEquals("jwt-1", sessionStore.storedToken)
    }

    @Test
    fun `hasActiveSession clears restored account when token is unauthorized`() = runTest {
        val restored = UserProfile("user-1", "demo@route.app", lastSyncTimestamp = 100L)
        val sessionStore = FakeSessionStore(user = restored, storedToken = "expired-jwt")
        val repository = BackendAuthRepository(
            authApi = FakeAuthApi(profileError = httpError(401)),
            sessionStore = sessionStore,
            userProfilesRepository = FakeUserProfilesRepository()
        )

        assertFalse(repository.hasActiveSession())
        assertNull(repository.currentUser.value)
        assertNull(sessionStore.storedToken)
    }

    private class FakeAuthApi(
        private val loginResponse: AuthResponseDto? = null,
        private val registerResponse: AuthResponseDto? = null,
        private val profileResponse: UserProfileResponseDto? = null,
        private val profileError: Throwable? = null
    ) : AuthApi {
        override suspend fun register(request: RegisterRequestDto): AuthResponseDto {
            return registerResponse ?: error("register not configured")
        }

        override suspend fun login(request: LoginRequestDto): AuthResponseDto {
            return loginResponse ?: error("login not configured")
        }

        override suspend fun getProfile(): UserProfileResponseDto {
            profileError?.let { throw it }
            return profileResponse ?: error("profile not configured")
        }
    }

    private class FakeSessionStore(
        private var user: UserProfile? = null,
        var storedToken: String? = null
    ) : AuthSessionStore {
        var loadCalls = 0
            private set

        override suspend fun loadActiveSession(): UserProfile? {
            loadCalls += 1
            return user
        }

        override suspend fun saveActiveSession(user: UserProfile, token: String) {
            this.user = user
            this.storedToken = token
        }

        override suspend fun clearActiveSession() {
            user = null
            storedToken = null
        }

        override fun getToken(): String? = storedToken
    }

    private class FakeUserProfilesRepository : UserProfilesRepository {
        var savedProfile: UserProfile? = null

        override suspend fun getById(userId: String): UserProfile? = savedProfile?.takeIf { it.id == userId }

        override suspend fun getByEmail(email: String): UserProfile? = savedProfile?.takeIf { it.email == email }

        override suspend fun upsertProfile(profile: UserProfile) {
            savedProfile = profile
        }
    }

    private companion object {
        fun httpError(code: Int): HttpException =
            HttpException(Response.error<Unit>(code, "{}".toResponseBody()))
    }
}
