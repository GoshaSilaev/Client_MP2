package com.example.myapplication.feature.splash

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.AppSettings
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.sync.SyncAction
import com.example.myapplication.data.sync.SyncPreview
import com.example.myapplication.data.sync.SyncRepository
import com.example.myapplication.data.sync.SyncResult
import com.example.myapplication.data.sync.SyncSnapshotSummary
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.Waypoint
import com.example.myapplication.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SplashViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `navigates to login when no active session`() = runTest {
        val syncRepository = FakeSyncRepository()
        val viewModel = SplashViewModel(
            authRepository = FakeAuthRepository(currentUser = null),
            settingsRepository = FakeSettingsRepository(),
            syncRepository = syncRepository,
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(),
                waypointsRepository = FakeWaypointsRepository()
            )
        )

        advanceUntilIdle()

        assertEquals(SplashDestination.LOGIN, viewModel.uiState.value.destination)
        assertEquals(0, syncRepository.syncCalls)
    }

    @Test
    fun `guest session skips bootstrap sync`() = runTest {
        val syncRepository = FakeSyncRepository()
        val viewModel = SplashViewModel(
            authRepository = FakeAuthRepository(currentUser = GuestSession.profile()),
            settingsRepository = FakeSettingsRepository(),
            syncRepository = syncRepository,
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(),
                waypointsRepository = FakeWaypointsRepository()
            )
        )

        advanceUntilIdle()

        assertEquals(SplashDestination.ROUTES, viewModel.uiState.value.destination)
        assertEquals(0, syncRepository.syncCalls)
    }

    @Test
    fun `account with empty local state triggers bootstrap sync`() = runTest {
        val syncRepository = FakeSyncRepository()
        val viewModel = SplashViewModel(
            authRepository = FakeAuthRepository(
                currentUser = UserProfile(
                    id = "user-1",
                    email = "demo@route.app",
                    lastSyncTimestamp = null
                )
            ),
            settingsRepository = FakeSettingsRepository(),
            syncRepository = syncRepository,
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(),
                waypointsRepository = FakeWaypointsRepository()
            )
        )

        advanceUntilIdle()

        assertEquals(SplashDestination.ROUTES, viewModel.uiState.value.destination)
        assertEquals(1, syncRepository.syncCalls)
    }

    @Test
    fun `bootstrap sync failure does not block saved local access`() = runTest {
        val syncRepository = FakeSyncRepository(
            failure = IllegalStateException("Нет сети")
        )
        val viewModel = SplashViewModel(
            authRepository = FakeAuthRepository(
                currentUser = UserProfile(
                    id = "user-1",
                    email = "demo@route.app",
                    lastSyncTimestamp = null
                )
            ),
            settingsRepository = FakeSettingsRepository(),
            syncRepository = syncRepository,
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(
                    Route(
                        id = "route-1",
                        userId = "user-1",
                        routeName = "Локальный маршрут",
                        geometry = emptyList(),
                        totalDistance = 0.0,
                        routeType = RouteType.HIKING,
                        createdAt = 1L,
                        updatedAt = 2L
                    )
                ),
                waypointsRepository = FakeWaypointsRepository()
            )
        )

        advanceUntilIdle()

        assertEquals(SplashDestination.ROUTES, viewModel.uiState.value.destination)
        assertEquals("Нет сети", viewModel.uiState.value.errorMessage)
        assertEquals(1, syncRepository.syncCalls)
    }

    @Test
    fun `account with local routes and sync timestamp skips bootstrap sync`() = runTest {
        val syncRepository = FakeSyncRepository()
        val viewModel = SplashViewModel(
            authRepository = FakeAuthRepository(
                currentUser = UserProfile(
                    id = "user-1",
                    email = "demo@route.app",
                    lastSyncTimestamp = 123L
                )
            ),
            settingsRepository = FakeSettingsRepository(),
            syncRepository = syncRepository,
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(
                    Route(
                        id = "route-1",
                        userId = "user-1",
                        routeName = "Тест",
                        geometry = emptyList(),
                        totalDistance = 0.0,
                        routeType = RouteType.HIKING,
                        createdAt = 1L,
                        updatedAt = 2L
                    )
                ),
                waypointsRepository = FakeWaypointsRepository()
            )
        )

        advanceUntilIdle()

        assertEquals(SplashDestination.ROUTES, viewModel.uiState.value.destination)
        assertEquals(0, syncRepository.syncCalls)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    private class FakeAuthRepository(
        currentUser: UserProfile?
    ) : AuthRepository {
        private val current = MutableStateFlow(currentUser)
        override val currentUser: StateFlow<UserProfile?> = current

        override suspend fun hasActiveSession(): Boolean = current.value != null

        override suspend fun continueAsGuest(): Result<UserProfile> {
            current.value = GuestSession.profile()
            return Result.success(current.value!!)
        }

        override suspend fun login(email: String, password: String): Result<UserProfile> {
            return Result.failure(UnsupportedOperationException())
        }

        override suspend fun register(email: String, password: String): Result<UserProfile> {
            return Result.failure(UnsupportedOperationException())
        }

        override suspend fun updateCurrentUserProfile(user: UserProfile) {
            current.value = user
        }

        override suspend fun logout() {
            current.value = null
        }
    }

    private class FakeSettingsRepository : SettingsRepository {
        override val settingsFlow: Flow<AppSettings> = flowOf(AppSettings())

        override suspend fun getSettings(): AppSettings = AppSettings()

        override suspend fun markAppLaunched() = Unit

        override suspend fun setDemoDataEnabled(enabled: Boolean) = Unit

        override suspend fun setUseImperialUnits(enabled: Boolean) = Unit

        override suspend fun setMockForecastMode(mode: MockForecastMode) = Unit
    }

    private class FakeSyncRepository(
        private val failure: Throwable? = null
    ) : SyncRepository {
        var syncCalls: Int = 0

        override suspend fun syncAll(): Result<SyncResult> {
            syncCalls += 1
            if (failure != null) return Result.failure(failure)
            return Result.success(
                SyncResult(
                    action = SyncAction.NO_CHANGES,
                    routeCount = 0,
                    waypointCount = 0,
                    forecastCount = 0,
                    completedAt = 1L,
                    remoteFilePath = "mock://sync"
                )
            )
        }

        override suspend fun getSyncPreview(): Result<SyncPreview> {
            return Result.success(
                SyncPreview(
                    localSummary = SyncSnapshotSummary(
                        routeCount = 0,
                        waypointCount = 0,
                        forecastCount = 0,
                        latestContentTimestamp = null
                    ),
                    remoteSummary = null,
                    suggestedAction = SyncAction.NO_CHANGES,
                    remoteFilePath = ""
                )
            )
        }
    }

    private class FakeRoutesRepository(
        private val routes: List<Route> = emptyList()
    ) : RoutesRepository {
        constructor(vararg routes: Route) : this(routes.toList())

        override suspend fun getRoutes(userId: String): List<Route> = routes

        override suspend fun getRouteById(userId: String, routeId: String): Route? {
            return routes.find { route -> route.id == routeId }
        }

        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route {
            throw UnsupportedOperationException()
        }

        override suspend fun updateRoute(route: Route): Route = route

        override suspend fun deleteRoute(userId: String, routeId: String) = Unit
    }

    private class FakeWaypointsRepository : WaypointsRepository {
        override suspend fun getWaypoints(routeId: String): List<Waypoint> = emptyList()

        override suspend fun getWaypointCount(routeId: String): Int = 0

        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? = null

        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint {
            throw UnsupportedOperationException()
        }

        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint = waypoint

        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = waypoint

        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? = null

        override suspend fun deleteWaypoint(routeId: String, waypointId: String) = Unit
    }
}
