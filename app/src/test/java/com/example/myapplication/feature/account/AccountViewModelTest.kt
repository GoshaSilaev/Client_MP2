package com.example.myapplication.feature.account

import android.net.Uri
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.backup.RouteBackupExportResult
import com.example.myapplication.data.backup.RouteBackupFileInfo
import com.example.myapplication.data.backup.RouteBackupImportResult
import com.example.myapplication.data.backup.RouteBackupRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.sync.SyncAction
import com.example.myapplication.data.sync.SyncPreview
import com.example.myapplication.data.sync.SyncRepository
import com.example.myapplication.data.sync.SyncResult
import com.example.myapplication.data.sync.SyncSnapshotSummary
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `account mode loads mock cloud preview and next sync action`() = runTest {
        val currentUser = UserProfile(
            id = "user-1",
            email = "demo@route.app",
            lastSyncTimestamp = 120L
        )
        val route = Route(
            id = "route-1",
            userId = currentUser.id,
            routeName = "Карельский трек",
            geometry = emptyList(),
            totalDistance = 12.0,
            routeType = RouteType.HIKING,
            createdAt = 1L,
            updatedAt = 200L
        )

        val viewModel = AccountViewModel(
            authRepository = FakeAuthRepository(currentUser),
            routeBackupRepository = FakeRouteBackupRepository(),
            userProfilesRepository = FakeUserProfilesRepository(currentUser),
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(route),
                waypointsRepository = FakeWaypointsRepository(
                    mapOf(route.id to 3)
                )
            ),
            syncRepository = FakeSyncRepository(
                preview = SyncPreview(
                    localSummary = SyncSnapshotSummary(
                        routeCount = 1,
                        waypointCount = 3,
                        forecastCount = 5,
                        latestContentTimestamp = 200L
                    ),
                    remoteSummary = SyncSnapshotSummary(
                        routeCount = 1,
                        waypointCount = 1,
                        forecastCount = 2,
                        latestContentTimestamp = 90L
                    ),
                    suggestedAction = SyncAction.UPLOAD,
                    remoteFilePath = "/tmp/mock-cloud/user-1-sync.json"
                )
            ),
            weatherRepository = FakeWeatherRepository()
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isAuthorized)
        assertTrue(!state.isGuestMode)
        assertEquals(1, state.routeCount)
        assertEquals(3, state.waypointCount)
        assertEquals(5, state.forecastCount)
        assertEquals(1, state.pendingSyncCount)
        assertEquals(SyncAction.UPLOAD, state.nextSyncAction)
        assertEquals(1, state.remoteRouteCount)
        assertEquals(1, state.remoteWaypointCount)
        assertEquals(2, state.remoteForecastCount)
        assertEquals("/tmp/mock-cloud/user-1-sync.json", state.remoteSyncPath)
    }

    @Test
    fun `starts with current profile visible before snapshot load`() = runTest {
        val currentUser = UserProfile(
            id = "user-1",
            email = "demo@route.app",
            lastSyncTimestamp = 120L
        )

        val viewModel = AccountViewModel(
            authRepository = FakeAuthRepository(currentUser),
            routeBackupRepository = FakeRouteBackupRepository(),
            userProfilesRepository = FakeUserProfilesRepository(currentUser),
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(),
                waypointsRepository = FakeWaypointsRepository(emptyMap())
            ),
            syncRepository = FakeSyncRepository(
                preview = SyncPreview(
                    localSummary = SyncSnapshotSummary(
                        routeCount = 0,
                        waypointCount = 0,
                        forecastCount = 0,
                        latestContentTimestamp = null
                    ),
                    remoteSummary = null,
                    suggestedAction = SyncAction.NO_CHANGES,
                    remoteFilePath = "/tmp/mock-cloud/user-1-sync.json"
                )
            ),
            weatherRepository = FakeWeatherRepository()
        )

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isAuthorized)
        assertEquals("demo@route.app", state.email)
    }

    @Test
    fun `reload keeps loaded profile visible`() = runTest {
        val currentUser = UserProfile(
            id = "user-1",
            email = "demo@route.app",
            lastSyncTimestamp = 120L
        )

        val viewModel = AccountViewModel(
            authRepository = FakeAuthRepository(currentUser),
            routeBackupRepository = FakeRouteBackupRepository(),
            userProfilesRepository = FakeUserProfilesRepository(currentUser),
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(),
                waypointsRepository = FakeWaypointsRepository(emptyMap())
            ),
            syncRepository = FakeSyncRepository(
                preview = SyncPreview(
                    localSummary = SyncSnapshotSummary(
                        routeCount = 0,
                        waypointCount = 0,
                        forecastCount = 0,
                        latestContentTimestamp = null
                    ),
                    remoteSummary = null,
                    suggestedAction = SyncAction.NO_CHANGES,
                    remoteFilePath = "/tmp/mock-cloud/user-1-sync.json"
                )
            ),
            weatherRepository = FakeWeatherRepository()
        )

        advanceUntilIdle()

        viewModel.reload()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("demo@route.app", viewModel.uiState.value.email)
    }

    @Test
    fun `guest mode keeps mock cloud preview hidden but shows local forecast count`() = runTest {
        val guest = GuestSession.profile()
        val route = Route(
            id = "route-1",
            userId = guest.id,
            routeName = "Гостевой маршрут",
            geometry = emptyList(),
            totalDistance = 4.0,
            routeType = RouteType.HIKING,
            createdAt = 1L,
            updatedAt = 2L
        )

        val viewModel = AccountViewModel(
            authRepository = FakeAuthRepository(guest),
            routeBackupRepository = FakeRouteBackupRepository(),
            userProfilesRepository = FakeUserProfilesRepository(guest),
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(route),
                waypointsRepository = FakeWaypointsRepository(
                    mapOf(route.id to 2)
                )
            ),
            syncRepository = FakeSyncRepository(
                preview = SyncPreview(
                    localSummary = SyncSnapshotSummary(
                        routeCount = 1,
                        waypointCount = 2,
                        forecastCount = 4,
                        latestContentTimestamp = 10L
                    ),
                    remoteSummary = null,
                    suggestedAction = SyncAction.NO_CHANGES,
                    remoteFilePath = ""
                )
            ),
            weatherRepository = FakeWeatherRepository()
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isGuestMode)
        assertEquals(4, state.forecastCount)
        assertEquals(0, state.pendingSyncCount)
        assertEquals(null, state.nextSyncAction)
        assertEquals(0, state.remoteRouteCount)
        assertEquals(null, state.syncPreviewErrorMessage)
    }

    @Test
    fun `account pending sync count ignores newer forecast updates`() = runTest {
        val currentUser = UserProfile(
            id = "user-1",
            email = "demo@route.app",
            lastSyncTimestamp = 120L
        )
        val route = Route(
            id = "route-1",
            userId = currentUser.id,
            routeName = "Карельский трек",
            geometry = emptyList(),
            totalDistance = 12.0,
            routeType = RouteType.HIKING,
            createdAt = 1L,
            updatedAt = 50L
        )

        val viewModel = AccountViewModel(
            authRepository = FakeAuthRepository(currentUser),
            routeBackupRepository = FakeRouteBackupRepository(),
            userProfilesRepository = FakeUserProfilesRepository(currentUser),
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(route),
                waypointsRepository = FakeWaypointsRepository(
                    mapOf(route.id to 1)
                )
            ),
            syncRepository = FakeSyncRepository(
                preview = SyncPreview(
                    localSummary = SyncSnapshotSummary(
                        routeCount = 1,
                        waypointCount = 1,
                        forecastCount = 1,
                        latestContentTimestamp = 150L
                    ),
                    remoteSummary = SyncSnapshotSummary(
                        routeCount = 1,
                        waypointCount = 1,
                        forecastCount = 1,
                        latestContentTimestamp = 100L
                    ),
                    suggestedAction = SyncAction.UPLOAD,
                    remoteFilePath = "/tmp/mock-cloud/user-1-sync.json"
                )
            ),
            weatherRepository = FakeWeatherRepository(
                bundlesByRouteId = mapOf(
                    route.id to listOf(
                        WaypointForecastBundle(
                            waypointId = "wp-1",
                            sourceForecasts = emptyList(),
                            aggregatedForecast = WeatherForecast(
                                id = "wf-1",
                                waypointId = "wp-1",
                                forecastTime = 200L,
                                temperatureC = 10.0,
                                windSpeedMs = 5.0,
                                windDirectionDeg = 90,
                                precipitationProbabilityPct = 20,
                                precipitationIntensityMmH = null,
                                pressureHpa = 1012.0,
                                sourceType = "AGGREGATED",
                                sourceName = "Демо-агрегатор",
                                lastUpdated = 150L,
                                conditionStatus = WeatherConditionStatus.FAVORABLE
                            )
                        )
                    )
                )
            )
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(0, state.pendingSyncCount)
    }

    @Test
    fun `save profile updates local account email`() = runTest {
        val currentUser = UserProfile(
            id = "user-1",
            email = "demo@route.app",
            lastSyncTimestamp = 120L
        )

        val viewModel = AccountViewModel(
            authRepository = FakeAuthRepository(currentUser),
            routeBackupRepository = FakeRouteBackupRepository(),
            userProfilesRepository = FakeUserProfilesRepository(currentUser),
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(),
                waypointsRepository = FakeWaypointsRepository(emptyMap())
            ),
            syncRepository = FakeSyncRepository(
                preview = SyncPreview(
                    localSummary = SyncSnapshotSummary(
                        routeCount = 0,
                        waypointCount = 0,
                        forecastCount = 0,
                        latestContentTimestamp = null
                    ),
                    remoteSummary = null,
                    suggestedAction = SyncAction.NO_CHANGES,
                    remoteFilePath = "/tmp/mock-cloud/user-1-sync.json"
                )
            ),
            weatherRepository = FakeWeatherRepository()
        )

        advanceUntilIdle()

        viewModel.onEditableEmailChange("updated@route.app")
        viewModel.saveProfile()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("updated@route.app", state.email)
        assertEquals("updated@route.app", state.editableEmail)
        assertEquals("Профиль сохранен", state.infoMessage)
        assertEquals(null, state.errorMessage)
        assertFalse(state.isUpdatingProfile)
    }

    @Test
    fun `save profile rejects invalid email`() = runTest {
        val currentUser = UserProfile(
            id = "user-1",
            email = "demo@route.app",
            lastSyncTimestamp = 120L
        )

        val viewModel = AccountViewModel(
            authRepository = FakeAuthRepository(currentUser),
            routeBackupRepository = FakeRouteBackupRepository(),
            userProfilesRepository = FakeUserProfilesRepository(currentUser),
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(),
                waypointsRepository = FakeWaypointsRepository(emptyMap())
            ),
            syncRepository = FakeSyncRepository(
                preview = SyncPreview(
                    localSummary = SyncSnapshotSummary(
                        routeCount = 0,
                        waypointCount = 0,
                        forecastCount = 0,
                        latestContentTimestamp = null
                    ),
                    remoteSummary = null,
                    suggestedAction = SyncAction.NO_CHANGES,
                    remoteFilePath = "/tmp/mock-cloud/user-1-sync.json"
                )
            ),
            weatherRepository = FakeWeatherRepository()
        )

        advanceUntilIdle()

        viewModel.onEditableEmailChange("wrong-email")
        viewModel.saveProfile()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Введите корректный email", state.editableEmailError)
        assertEquals("demo@route.app", state.email)
        assertFalse(state.isUpdatingProfile)
    }

    @Test
    fun `guest mode blocks profile edit`() = runTest {
        val guest = GuestSession.profile()

        val viewModel = AccountViewModel(
            authRepository = FakeAuthRepository(guest),
            routeBackupRepository = FakeRouteBackupRepository(),
            userProfilesRepository = FakeUserProfilesRepository(guest),
            getRoutesWithWaypointCountUseCase = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(),
                waypointsRepository = FakeWaypointsRepository(emptyMap())
            ),
            syncRepository = FakeSyncRepository(
                preview = SyncPreview(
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
            ),
            weatherRepository = FakeWeatherRepository()
        )

        advanceUntilIdle()

        viewModel.onEditableEmailChange("new@route.app")
        viewModel.saveProfile()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("В гостевом режиме профиль не редактируется", state.errorMessage)
        assertTrue(state.isGuestMode)
        assertFalse(state.isUpdatingProfile)
    }

    private class FakeAuthRepository(
        currentUser: UserProfile?,
        private val updateError: Throwable? = null
    ) : AuthRepository {
        private val current = MutableStateFlow(currentUser)
        override val currentUser: StateFlow<UserProfile?> = current

        override suspend fun hasActiveSession(): Boolean = current.value != null
        override suspend fun continueAsGuest(): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun login(email: String, password: String): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun register(email: String, password: String): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun updateCurrentUserProfile(user: UserProfile) {
            updateError?.let { throw it }
            current.value = user
        }
        override suspend fun logout() {
            current.value = null
        }
    }

    private class FakeRouteBackupRepository : RouteBackupRepository {
        override suspend fun getLatestBackupInfo(userId: String): RouteBackupFileInfo? = null
        override suspend fun exportBackup(userId: String): RouteBackupExportResult = throw UnsupportedOperationException()
        override suspend fun exportBackupToUri(userId: String, destinationUri: Uri): RouteBackupExportResult = throw UnsupportedOperationException()
        override suspend fun importLatestBackup(userId: String): RouteBackupImportResult = throw UnsupportedOperationException()
        override suspend fun importBackupFromUri(userId: String, sourceUri: Uri): RouteBackupImportResult = throw UnsupportedOperationException()
    }

    private class FakeUserProfilesRepository(
        private val profile: UserProfile?
    ) : UserProfilesRepository {
        override suspend fun getById(userId: String): UserProfile? = profile
        override suspend fun getByEmail(email: String): UserProfile? = profile?.takeIf { it.email == email }
        override suspend fun upsertProfile(profile: UserProfile) = Unit
    }

    private class FakeSyncRepository(
        private val preview: SyncPreview
    ) : SyncRepository {
        override suspend fun syncAll(): Result<SyncResult> {
            return Result.success(
                SyncResult(
                    action = preview.suggestedAction,
                    routeCount = preview.localSummary.routeCount,
                    waypointCount = preview.localSummary.waypointCount,
                    forecastCount = preview.localSummary.forecastCount,
                    completedAt = 1L,
                    remoteFilePath = preview.remoteFilePath
                )
            )
        }

        override suspend fun getSyncPreview(): Result<SyncPreview> = Result.success(preview)
    }

    private class FakeWeatherRepository(
        private val bundlesByRouteId: Map<String, List<WaypointForecastBundle>> = emptyMap()
    ) : WeatherRepository {
        override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? = null
        override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? = null
        override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> {
            return bundlesByRouteId[routeId].orEmpty()
        }
        override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> {
            return bundlesByRouteId[routeId].orEmpty()
        }
    }

    private class FakeRoutesRepository(
        private val routes: List<Route>
    ) : RoutesRepository {
        constructor(vararg routes: Route) : this(routes.toList())

        override suspend fun getRoutes(userId: String): List<Route> = routes
        override suspend fun getRouteById(userId: String, routeId: String): Route? {
            return routes.firstOrNull { route -> route.id == routeId }
        }
        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route {
            throw UnsupportedOperationException()
        }
        override suspend fun updateRoute(route: Route): Route = route
        override suspend fun deleteRoute(userId: String, routeId: String) = Unit
    }

    private class FakeWaypointsRepository(
        private val countsByRouteId: Map<String, Int>
    ) : WaypointsRepository {
        override suspend fun getWaypoints(routeId: String): List<Waypoint> = emptyList()
        override suspend fun getWaypointCount(routeId: String): Int = countsByRouteId[routeId] ?: 0
        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? = null
        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint = throw UnsupportedOperationException()
        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint = waypoint
        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = waypoint
        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? = null
        override suspend fun deleteWaypoint(routeId: String, waypointId: String) = Unit
    }
}
