package com.example.myapplication.feature.routes

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.AppSettings
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetRouteWeatherSummaryUseCase
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.domain.usecase.RouteWithWaypointCount
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoutesListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    class FakeAuthRepository(user: UserProfile?) : AuthRepository {
        override val currentUser = MutableStateFlow(user)
        override suspend fun continueAsGuest(): Result<UserProfile> =
            Result.success(currentUser.value!!)
        override suspend fun register(email: String, password: String): Result<UserProfile> =
            Result.success(currentUser.value!!)

        override suspend fun login(email: String, password: String): Result<UserProfile> =
            Result.success(currentUser.value!!)

        override suspend fun logout() = Unit
        override suspend fun updateCurrentUserProfile(user: UserProfile) = Unit
        override suspend fun hasActiveSession(): Boolean = currentUser.value != null
    }

    class FakeRoutesRepository(private val data: List<Route> = emptyList()) : RoutesRepository {
        override suspend fun getRoutes(userId: String): List<Route> = data
        override suspend fun getRouteById(userId: String, routeId: String): Route? = data.find { it.id == routeId }
        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route {
            return Route("r-new", userId, routeName, emptyList(), 0.0, routeType, 0L, 0L)
        }

        override suspend fun updateRoute(route: Route): Route = route
        override suspend fun deleteRoute(userId: String, routeId: String) {}
    }

    class FakeSettingsRepository : SettingsRepository {
        private val state = MutableStateFlow(AppSettings())
        override val settingsFlow: Flow<AppSettings> = state
        override suspend fun getSettings(): AppSettings = state.value
        override suspend fun markAppLaunched() = Unit
        override suspend fun setDemoDataEnabled(enabled: Boolean) {
            state.value = state.value.copy(demoDataEnabled = enabled)
        }
        override suspend fun setUseImperialUnits(enabled: Boolean) {
            state.value = state.value.copy(useImperialUnits = enabled)
        }
        override suspend fun setMockForecastMode(mode: MockForecastMode) {
            state.value = state.value.copy(mockForecastMode = mode)
        }
    }

    class FakeWeatherRepository(
        private val bundlesByRouteId: Map<String, List<WaypointForecastBundle>> = emptyMap()
    ) : WeatherRepository {
        override suspend fun getForecastBundlesByRouteId(routeId: String) =
            bundlesByRouteId[routeId].orEmpty()

        override suspend fun refreshForecastByRouteId(routeId: String) =
            bundlesByRouteId[routeId].orEmpty()

        override suspend fun getForecastBundleByWaypointId(waypointId: String) = null
        override suspend fun getForecastByWaypointId(waypointId: String) = null
    }

    class FakeWaypointsRepository(
        private val waypointCountByRouteId: Map<String, Int> = emptyMap()
    ) : com.example.myapplication.data.waypoints.WaypointsRepository {
        override suspend fun getWaypoints(routeId: String) = emptyList<com.example.myapplication.model.Waypoint>()
        override suspend fun getWaypointCount(routeId: String) = waypointCountByRouteId[routeId] ?: 0
        override suspend fun getWaypointById(routeId: String, waypointId: String) = null
        override suspend fun createWaypoint(routeId: String, pointName: String?) = throw NotImplementedError()
        override suspend fun upsertWaypoint(waypoint: com.example.myapplication.model.Waypoint) = waypoint
        override suspend fun updateWaypoint(waypoint: com.example.myapplication.model.Waypoint) = waypoint
        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int) = null
        override suspend fun deleteWaypoint(routeId: String, waypointId: String) {}
    }

    @Test
    fun `loadRoutes emits Empty state when no routes exist`() = runTest {
        // Arrange
        val authRepo = FakeAuthRepository(UserProfile("u1", "test@test.com"))
        val routesRepo = FakeRoutesRepository()
        val waypointsRepo = FakeWaypointsRepository()
        val weatherRepo = FakeWeatherRepository()
        val useCase = GetRoutesWithWaypointCountUseCase(routesRepo, waypointsRepo)

        val viewModel = RoutesListViewModel(
            authRepository = authRepo,
            routesRepository = routesRepo,
            settingsRepository = FakeSettingsRepository(),
            getRoutesWithWaypointCount = useCase,
            getRouteWeatherSummary = GetRouteWeatherSummaryUseCase(weatherRepo)
        )

        // Act
        viewModel.loadRoutes()
        advanceUntilIdle()

        // Assert
        assertTrue(viewModel.uiState.value is RoutesUiState.Empty)
    }

    @Test
    fun `loadRoutes emits Content state when routes exist`() = runTest {
        // Arrange
        val user = UserProfile("u1", "test@test.com")
        val authRepo = FakeAuthRepository(user)
        val route1 = Route("r1", "u1", "Test Route", emptyList(), 0.0, RouteType.HIKING, 0L, 0L)
        val routesRepo = FakeRoutesRepository(listOf(route1))
        val waypointsRepo = FakeWaypointsRepository()
        val weatherRepo = FakeWeatherRepository()
        val useCase = GetRoutesWithWaypointCountUseCase(routesRepo, waypointsRepo)

        val viewModel = RoutesListViewModel(
            authRepository = authRepo,
            routesRepository = routesRepo,
            settingsRepository = FakeSettingsRepository(),
            getRoutesWithWaypointCount = useCase,
            getRouteWeatherSummary = GetRouteWeatherSummaryUseCase(weatherRepo)
        )

        // Act
        viewModel.loadRoutes()
        advanceUntilIdle()

        // Assert
        val state = viewModel.uiState.value
        assertTrue(state is RoutesUiState.Content)
        val contentState = state as RoutesUiState.Content
        assertEquals(1, contentState.routes.size)
        assertEquals("Test Route", contentState.routes[0].route.routeName)
    }

    @Test
    fun `loadRoutes marks route pending when forecast newer than last sync`() = runTest {
        val user = UserProfile("u1", "test@test.com", lastSyncTimestamp = 100L)
        val authRepo = FakeAuthRepository(user)
        val route = Route("r1", "u1", "Test Route", emptyList(), 0.0, RouteType.HIKING, 0L, 50L)
        val routesRepo = FakeRoutesRepository(listOf(route))
        val waypointsRepo = FakeWaypointsRepository(mapOf(route.id to 1))
        val weatherRepo = FakeWeatherRepository(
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
        val useCase = GetRoutesWithWaypointCountUseCase(routesRepo, waypointsRepo)

        val viewModel = RoutesListViewModel(
            authRepository = authRepo,
            routesRepository = routesRepo,
            settingsRepository = FakeSettingsRepository(),
            getRoutesWithWaypointCount = useCase,
            getRouteWeatherSummary = GetRouteWeatherSummaryUseCase(weatherRepo)
        )

        viewModel.loadRoutes()
        advanceUntilIdle()

        val state = viewModel.uiState.value as RoutesUiState.Content
        assertTrue(state.routes.first().isPendingSync)
    }

    companion object {
        fun mockRoutesRepo() = object : RoutesRepository {
            override suspend fun getRoutes(userId: String) = emptyList<Route>()
            override suspend fun getRouteById(userId: String, routeId: String) = null
            override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType) =
                throw NotImplementedError()

            override suspend fun updateRoute(route: Route) = route
            override suspend fun deleteRoute(userId: String, routeId: String) {}
        }

        fun mockWaypointsRepo() = object : com.example.myapplication.data.waypoints.WaypointsRepository {
            override suspend fun getWaypoints(routeId: String) = emptyList<com.example.myapplication.model.Waypoint>()
            override suspend fun getWaypointCount(routeId: String) = 0
            override suspend fun getWaypointById(routeId: String, waypointId: String) = null
            override suspend fun createWaypoint(routeId: String, pointName: String?) = throw NotImplementedError()
            override suspend fun upsertWaypoint(waypoint: com.example.myapplication.model.Waypoint) = waypoint
            override suspend fun updateWaypoint(waypoint: com.example.myapplication.model.Waypoint) = waypoint
            override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int) = null
            override suspend fun deleteWaypoint(routeId: String, waypointId: String) {}
        }
    }
}
