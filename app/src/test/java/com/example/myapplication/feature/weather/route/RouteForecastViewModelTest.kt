package com.example.myapplication.feature.weather.route

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.AppSettings
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.model.GeoPoint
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RouteForecastViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `load forecast builds content with stale info message`() = runTest {
        val route = Route(
            id = "route-2",
            userId = "user-1",
            routeName = "Ладожский берег",
            geometry = listOf(
                GeoPoint(61.0022, 30.1155),
                GeoPoint(61.0140, 30.1751)
            ),
            totalDistance = 8.3,
            routeType = RouteType.WATER,
            createdAt = 1L,
            updatedAt = 2L
        )
        val waypoint = Waypoint(
            id = "wp-1",
            routeId = route.id,
            latitude = 61.0022,
            longitude = 30.1155,
            pointName = "Пирс",
            estimatedArrivalTime = 10L,
            orderIndex = 0
        )
        val aggregated = WeatherForecast(
            id = "wf-1",
            waypointId = waypoint.id,
            forecastTime = 100L,
            temperatureC = 8.0,
            windSpeedMs = 10.0,
            windDirectionDeg = 120,
            precipitationProbabilityPct = 35,
            precipitationIntensityMmH = 0.5,
            pressureHpa = 1008.0,
            waveHeightM = 1.7,
            wavePeriodSeconds = 5.0,
            sourceType = "AGGREGATED",
            sourceName = "Mock Aggregator",
            lastUpdated = 90L,
            conditionStatus = WeatherConditionStatus.ATTENTION,
            statusExplanation = "Итоговый статус пришел из mock API."
        )

        val viewModel = RouteForecastViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(currentUser = UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = FakeWaypointsRepository(listOf(waypoint)),
            weatherRepository = FakeWeatherRepository(
                bundlesByRouteId = mapOf(
                    route.id to listOf(
                        WaypointForecastBundle(
                            waypointId = waypoint.id,
                            sourceForecasts = listOf(aggregated.copy(id = "wf-source", sourceType = "SOURCE")),
                            aggregatedForecast = aggregated,
                            isStale = true,
                            message = "Показан последний сохраненный прогноз."
                        )
                    )
                )
            ),
            settingsRepository = FakeSettingsRepository(
                AppSettings(useImperialUnits = false, mockForecastMode = MockForecastMode.AUTO)
            )
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as RouteForecastUiState.Content
        assertEquals("Ладожский берег", state.routeName)
        assertEquals(RouteType.WATER, state.routeType)
        assertEquals(1, state.items.size)
        assertTrue(state.infoMessage!!.contains("последнего сохраненного прогноза"))
        assertEquals(1.7, state.items.first().aggregatedForecast!!.waveHeightM!!, 0.0)
        assertEquals("Итоговый статус пришел из mock API.", state.items.first().statusExplanation)
        assertTrue(!state.items.first().hasPartialData)
    }

    @Test
    fun `load forecast marks partial data when parameters missing`() = runTest {
        val route = Route(
            id = "route-1",
            userId = "user-1",
            routeName = "Карельский трек",
            geometry = emptyList(),
            totalDistance = 1.0,
            routeType = RouteType.HIKING,
            createdAt = 1L,
            updatedAt = 2L
        )
        val waypoint = Waypoint(
            id = "wp-1",
            routeId = route.id,
            latitude = 61.0,
            longitude = 30.0,
            pointName = "Лагерь",
            estimatedArrivalTime = 20L,
            orderIndex = 0
        )
        val aggregated = WeatherForecast(
            id = "wf-1",
            waypointId = waypoint.id,
            forecastTime = 100L,
            temperatureC = 9.0,
            windSpeedMs = 8.0,
            windDirectionDeg = 180,
            precipitationProbabilityPct = 55,
            precipitationIntensityMmH = null,
            pressureHpa = 1007.0,
            waveHeightM = null,
            wavePeriodSeconds = null,
            sourceType = "AGGREGATED",
            sourceName = "Mock Aggregator",
            lastUpdated = 90L,
            conditionStatus = WeatherConditionStatus.ATTENTION,
            isPartialData = true,
            partialDataExplanation = "Часть источников не вернула: интенсивность осадков."
        )

        val viewModel = RouteForecastViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(currentUser = UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = FakeWaypointsRepository(listOf(waypoint)),
            weatherRepository = FakeWeatherRepository(
                bundlesByRouteId = mapOf(
                    route.id to listOf(
                        WaypointForecastBundle(
                            waypointId = waypoint.id,
                            sourceForecasts = emptyList(),
                            aggregatedForecast = aggregated
                        )
                    )
                )
            ),
            settingsRepository = FakeSettingsRepository(AppSettings())
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as RouteForecastUiState.Content
        assertEquals(RouteType.HIKING, state.routeType)
        assertTrue(state.items.first().hasPartialData)
        assertTrue(state.items.first().partialDataMessage!!.contains("интенсивность осадков"))
        assertTrue(state.infoMessage!!.contains("неполный набор"))
    }

    @Test
    fun `load forecast does not mark partial data from nullable optional fields alone`() = runTest {
        val route = Route(
            id = "route-1",
            userId = "user-1",
            routeName = "Карельский трек",
            geometry = emptyList(),
            totalDistance = 1.0,
            routeType = RouteType.HIKING,
            createdAt = 1L,
            updatedAt = 2L
        )
        val waypoint = Waypoint(
            id = "wp-1",
            routeId = route.id,
            latitude = 61.0,
            longitude = 30.0,
            pointName = "Лагерь",
            estimatedArrivalTime = 20L,
            orderIndex = 0
        )
        val aggregated = WeatherForecast(
            id = "wf-1",
            waypointId = waypoint.id,
            forecastTime = 100L,
            temperatureC = 9.0,
            windSpeedMs = 8.0,
            windDirectionDeg = 180,
            precipitationProbabilityPct = 55,
            precipitationIntensityMmH = null,
            pressureHpa = 1007.0,
            waveHeightM = null,
            wavePeriodSeconds = null,
            sourceType = "AGGREGATED",
            sourceName = "Mock Aggregator",
            lastUpdated = 90L,
            conditionStatus = WeatherConditionStatus.ATTENTION
        )

        val viewModel = RouteForecastViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(currentUser = UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = FakeWaypointsRepository(listOf(waypoint)),
            weatherRepository = FakeWeatherRepository(
                bundlesByRouteId = mapOf(
                    route.id to listOf(
                        WaypointForecastBundle(
                            waypointId = waypoint.id,
                            sourceForecasts = emptyList(),
                            aggregatedForecast = aggregated
                        )
                    )
                )
            ),
            settingsRepository = FakeSettingsRepository(AppSettings())
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as RouteForecastUiState.Content
        assertTrue(!state.items.first().hasPartialData)
        assertEquals(null, state.items.first().partialDataMessage)
    }

    @Test
    fun `load forecast returns session error when user missing`() = runTest {
        val viewModel = RouteForecastViewModel(
            routeId = "route-1",
            authRepository = FakeAuthRepository(currentUser = null),
            routesRepository = FakeRoutesRepository(null),
            waypointsRepository = FakeWaypointsRepository(emptyList()),
            weatherRepository = FakeWeatherRepository(),
            settingsRepository = FakeSettingsRepository(AppSettings())
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as RouteForecastUiState.Error
        assertTrue(state.message.contains("Сессия не найдена"))
    }

    private class FakeAuthRepository(
        currentUser: UserProfile?
    ) : AuthRepository {
        private val current = MutableStateFlow(currentUser)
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
        private val route: Route?
    ) : RoutesRepository {
        override suspend fun getRoutes(userId: String): List<Route> = listOfNotNull(route)
        override suspend fun getRouteById(userId: String, routeId: String): Route? = route
        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route {
            throw UnsupportedOperationException()
        }
        override suspend fun updateRoute(route: Route): Route = throw UnsupportedOperationException()
        override suspend fun deleteRoute(userId: String, routeId: String) = Unit
    }

    private class FakeWaypointsRepository(
        private val waypoints: List<Waypoint>
    ) : WaypointsRepository {
        override suspend fun getWaypoints(routeId: String): List<Waypoint> = waypoints
        override suspend fun getWaypointCount(routeId: String): Int = waypoints.size
        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? {
            return waypoints.firstOrNull { waypoint -> waypoint.id == waypointId }
        }
        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint = throw UnsupportedOperationException()
        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint = throw UnsupportedOperationException()
        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = throw UnsupportedOperationException()
        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? = throw UnsupportedOperationException()
        override suspend fun deleteWaypoint(routeId: String, waypointId: String) = Unit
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

    private class FakeSettingsRepository(
        initial: AppSettings
    ) : SettingsRepository {
        private val state = MutableStateFlow(initial)
        override val settingsFlow = state

        override suspend fun getSettings(): AppSettings = state.value
        override suspend fun markAppLaunched() {
            state.value = state.value.copy(isFirstLaunch = false)
        }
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
}
