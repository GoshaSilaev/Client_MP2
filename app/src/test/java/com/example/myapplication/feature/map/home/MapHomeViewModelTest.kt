package com.example.myapplication.feature.map.home

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.AppSettings
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetRouteWeatherSummaryUseCase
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapHomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `loadHome ignores forecast updates for route sync status`() = runTest {
        val user = UserProfile("u1", "test@test.com", lastSyncTimestamp = 100L)
        val route = Route(
            id = "r1",
            userId = user.id,
            routeName = "Test Route",
            geometry = emptyList(),
            totalDistance = 0.0,
            routeType = RouteType.HIKING,
            createdAt = 0L,
            updatedAt = 50L
        )

        val viewModel = MapHomeViewModel(
            authRepository = FakeAuthRepository(user),
            routesRepository = FakeRoutesRepository(route),
            settingsRepository = FakeSettingsRepository(),
            getRoutesWithWaypointCount = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(route),
                waypointsRepository = FakeWaypointsRepository(
                    countsByRouteId = mapOf(route.id to 1),
                    waypointsByRouteId = mapOf(
                        route.id to listOf(
                            Waypoint(
                                id = "wp-1",
                                routeId = route.id,
                                latitude = 61.0,
                                longitude = 30.0,
                                pointName = "Лагерь",
                                estimatedArrivalTime = 200L,
                                orderIndex = 0
                            )
                        )
                    )
                )
            ),
            getRouteWeatherSummary = GetRouteWeatherSummaryUseCase(
                FakeWeatherRepository(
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
                                    conditionStatus = WeatherConditionStatus.FAVORABLE,
                                    statusExplanation = "mock summary"
                                )
                            )
                        )
                    )
                )
            ),
            waypointsRepository = FakeWaypointsRepository(
                countsByRouteId = mapOf(route.id to 1),
                waypointsByRouteId = mapOf(
                    route.id to listOf(
                        Waypoint(
                            id = "wp-1",
                            routeId = route.id,
                            latitude = 61.0,
                            longitude = 30.0,
                            pointName = "Лагерь",
                            estimatedArrivalTime = 200L,
                            orderIndex = 0
                        )
                    )
                )
            ),
            workDispatcher = mainDispatcherRule.dispatcher
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as MapHomeUiState.Content
        assertFalse(state.routes.first().isPendingSync)
        assertEquals(WeatherConditionStatus.FAVORABLE, state.routes.first().waypoints.single().status)
        assertEquals("mock summary", state.routes.first().waypoints.single().statusExplanation)
        assertEquals("u1", user.id)
    }

    @Test
    fun `loadHome builds waypoint summary when backend explanation is missing`() = runTest {
        val user = UserProfile("u1", "test@test.com", lastSyncTimestamp = 500L)
        val route = Route(
            id = "r1",
            userId = user.id,
            routeName = "Test Route",
            geometry = emptyList(),
            totalDistance = 0.0,
            routeType = RouteType.HIKING,
            createdAt = 0L,
            updatedAt = 50L
        )
        val waypoint = Waypoint(
            id = "wp-1",
            routeId = route.id,
            latitude = 61.0,
            longitude = 30.0,
            pointName = "Лагерь",
            estimatedArrivalTime = 200L,
            orderIndex = 0
        )
        val waypointsRepository = FakeWaypointsRepository(
            countsByRouteId = mapOf(route.id to 1),
            waypointsByRouteId = mapOf(route.id to listOf(waypoint))
        )

        val viewModel = MapHomeViewModel(
            authRepository = FakeAuthRepository(user),
            routesRepository = FakeRoutesRepository(route),
            settingsRepository = FakeSettingsRepository(),
            getRoutesWithWaypointCount = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(route),
                waypointsRepository = waypointsRepository
            ),
            getRouteWeatherSummary = GetRouteWeatherSummaryUseCase(
                FakeWeatherRepository(
                    bundlesByRouteId = mapOf(
                        route.id to listOf(
                            WaypointForecastBundle(
                                waypointId = waypoint.id,
                                sourceForecasts = emptyList(),
                                aggregatedForecast = WeatherForecast(
                                    id = "wf-1",
                                    waypointId = waypoint.id,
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
                                    conditionStatus = WeatherConditionStatus.FAVORABLE,
                                    statusExplanation = null
                                )
                            )
                        )
                    )
                )
            ),
            waypointsRepository = waypointsRepository,
            workDispatcher = mainDispatcherRule.dispatcher
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as MapHomeUiState.Content
        assertTrue(
            state.routes.first().waypoints.single().statusExplanation.orEmpty()
                .startsWith("Итоговый статус: Благоприятно.")
        )
    }

    @Test
    fun `loadHome keeps focus on requested waypoint`() = runTest {
        val user = UserProfile("u1", "test@test.com", lastSyncTimestamp = 100L)
        val route = Route(
            id = "r1",
            userId = user.id,
            routeName = "Test Route",
            geometry = emptyList(),
            totalDistance = 0.0,
            routeType = RouteType.HIKING,
            createdAt = 0L,
            updatedAt = 50L
        )
        val waypointsRepository = FakeWaypointsRepository(
            countsByRouteId = mapOf(route.id to 2),
            waypointsByRouteId = mapOf(
                route.id to listOf(
                    Waypoint(
                        id = "wp-1",
                        routeId = route.id,
                        latitude = 61.0,
                        longitude = 30.0,
                        pointName = "Лагерь",
                        estimatedArrivalTime = 200L,
                        orderIndex = 0
                    ),
                    Waypoint(
                        id = "wp-2",
                        routeId = route.id,
                        latitude = 61.1,
                        longitude = 30.1,
                        pointName = "Финиш",
                        estimatedArrivalTime = 300L,
                        orderIndex = 1
                    )
                )
            )
        )

        val viewModel = MapHomeViewModel(
            authRepository = FakeAuthRepository(user),
            routesRepository = FakeRoutesRepository(route),
            settingsRepository = FakeSettingsRepository(),
            getRoutesWithWaypointCount = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(route),
                waypointsRepository = waypointsRepository
            ),
            getRouteWeatherSummary = GetRouteWeatherSummaryUseCase(
                FakeWeatherRepository(
                    bundlesByRouteId = mapOf(route.id to emptyList())
                )
            ),
            waypointsRepository = waypointsRepository,
            workDispatcher = mainDispatcherRule.dispatcher
        )

        advanceUntilIdle()
        viewModel.loadHome(selectedRouteId = route.id, focusedWaypointId = "wp-2")
        advanceUntilIdle()

        val state = viewModel.uiState.value as MapHomeUiState.Content
        assertEquals(route.id, state.selectedRouteId)
        assertEquals("wp-2", state.focusedWaypointId)

        viewModel.clearWaypointFocus()

        val clearedState = viewModel.uiState.value as MapHomeUiState.Content
        assertNull(clearedState.focusedWaypointId)
    }

    @Test
    fun `loadHome keeps selected route on plain reload`() = runTest {
        val user = UserProfile("u1", "test@test.com", lastSyncTimestamp = 100L)
        val firstRoute = Route(
            id = "r1",
            userId = user.id,
            routeName = "First",
            geometry = emptyList(),
            totalDistance = 0.0,
            routeType = RouteType.HIKING,
            createdAt = 0L,
            updatedAt = 10L
        )
        val secondRoute = firstRoute.copy(
            id = "r2",
            routeName = "Second",
            updatedAt = 20L
        )

        val viewModel = MapHomeViewModel(
            authRepository = FakeAuthRepository(user),
            routesRepository = FakeRoutesRepository(firstRoute, secondRoute),
            settingsRepository = FakeSettingsRepository(),
            getRoutesWithWaypointCount = GetRoutesWithWaypointCountUseCase(
                routesRepository = FakeRoutesRepository(firstRoute, secondRoute),
                waypointsRepository = FakeWaypointsRepository(
                    countsByRouteId = emptyMap(),
                    waypointsByRouteId = emptyMap()
                )
            ),
            getRouteWeatherSummary = GetRouteWeatherSummaryUseCase(
                FakeWeatherRepository(
                    bundlesByRouteId = emptyMap()
                )
            ),
            waypointsRepository = FakeWaypointsRepository(
                countsByRouteId = emptyMap(),
                waypointsByRouteId = emptyMap()
            ),
            workDispatcher = mainDispatcherRule.dispatcher
        )

        advanceUntilIdle()
        viewModel.selectRoute(secondRoute.id)

        viewModel.loadHome()

        assertTrue(viewModel.uiState.value is MapHomeUiState.Content)

        advanceUntilIdle()

        val state = viewModel.uiState.value as MapHomeUiState.Content
        assertEquals(secondRoute.id, state.selectedRouteId)
    }

    @Test
    fun `deleteRoute removes route from home list`() = runTest {
        val user = UserProfile("u1", "test@test.com", lastSyncTimestamp = 100L)
        val firstRoute = Route(
            id = "r1",
            userId = user.id,
            routeName = "First",
            geometry = emptyList(),
            totalDistance = 0.0,
            routeType = RouteType.HIKING,
            createdAt = 0L,
            updatedAt = 10L
        )
        val secondRoute = firstRoute.copy(
            id = "r2",
            routeName = "Second",
            updatedAt = 20L
        )
        val routesRepository = FakeRoutesRepository(firstRoute, secondRoute)
        val waypointsRepository = FakeWaypointsRepository(
            countsByRouteId = emptyMap(),
            waypointsByRouteId = emptyMap()
        )
        val viewModel = MapHomeViewModel(
            authRepository = FakeAuthRepository(user),
            routesRepository = routesRepository,
            settingsRepository = FakeSettingsRepository(),
            getRoutesWithWaypointCount = GetRoutesWithWaypointCountUseCase(
                routesRepository = routesRepository,
                waypointsRepository = waypointsRepository
            ),
            getRouteWeatherSummary = GetRouteWeatherSummaryUseCase(
                FakeWeatherRepository(bundlesByRouteId = emptyMap())
            ),
            waypointsRepository = waypointsRepository,
            workDispatcher = mainDispatcherRule.dispatcher
        )

        advanceUntilIdle()
        viewModel.deleteRoute(firstRoute.id)
        advanceUntilIdle()

        val state = viewModel.uiState.value as MapHomeUiState.Content
        assertEquals(listOf(secondRoute.id), state.routes.map { item -> item.route.id })
        assertEquals(secondRoute.id, state.selectedRouteId)
        assertEquals("Маршрут удален.", state.infoMessage)
    }

    private class FakeAuthRepository(user: UserProfile?) : AuthRepository {
        private val current = MutableStateFlow(user)
        override val currentUser: StateFlow<UserProfile?> = current
        override suspend fun hasActiveSession(): Boolean = current.value != null
        override suspend fun continueAsGuest(): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun login(email: String, password: String): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun register(email: String, password: String): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun updateCurrentUserProfile(user: UserProfile) {
            current.value = user
        }
        override suspend fun logout() {
            current.value = null
        }
    }

    private class FakeRoutesRepository(
        routes: List<Route>
    ) : RoutesRepository {
        private val routes = routes.toMutableList()

        constructor(vararg routes: Route) : this(routes.toList())

        override suspend fun getRoutes(userId: String): List<Route> = routes
        override suspend fun getRouteById(userId: String, routeId: String): Route? {
            return routes.firstOrNull { route -> route.id == routeId }
        }
        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route {
            throw UnsupportedOperationException()
        }
        override suspend fun updateRoute(route: Route): Route = route
        override suspend fun deleteRoute(userId: String, routeId: String) {
            routes.removeAll { route -> route.id == routeId }
        }
    }

    private class FakeSettingsRepository : SettingsRepository {
        private val state = MutableStateFlow(AppSettings())
        override val settingsFlow: Flow<AppSettings> = state
        override suspend fun getSettings(): AppSettings = state.value
        override suspend fun markAppLaunched() = Unit
        override suspend fun setDemoDataEnabled(enabled: Boolean) {
            state.value = state.value.copy(demoDataEnabled = enabled)
        }
    }

    private class FakeWaypointsRepository(
        private val countsByRouteId: Map<String, Int>,
        private val waypointsByRouteId: Map<String, List<Waypoint>>
    ) : WaypointsRepository {
        override suspend fun getWaypoints(routeId: String): List<Waypoint> = waypointsByRouteId[routeId].orEmpty()
        override suspend fun getWaypointCount(routeId: String): Int = countsByRouteId[routeId] ?: 0
        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? {
            return waypointsByRouteId[routeId].orEmpty().firstOrNull { waypoint -> waypoint.id == waypointId }
        }
        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint = throw UnsupportedOperationException()
        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint = waypoint
        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = waypoint
        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? = null
        override suspend fun deleteWaypoint(routeId: String, waypointId: String) = Unit
    }

    private class FakeWeatherRepository(
        private val bundlesByRouteId: Map<String, List<WaypointForecastBundle>>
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
}
