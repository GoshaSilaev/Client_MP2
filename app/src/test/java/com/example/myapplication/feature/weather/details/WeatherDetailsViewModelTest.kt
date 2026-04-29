package com.example.myapplication.feature.weather.details

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.AppSettings
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetWaypointForecastBundleUseCase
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
class WeatherDetailsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `load forecast builds content with wave explanation`() = runTest {
        val waypoint = Waypoint(
            id = "wp-1",
            routeId = "route-2",
            latitude = 61.0,
            longitude = 30.0,
            pointName = "Пирс",
            estimatedArrivalTime = 100L,
            orderIndex = 0
        )
        val aggregated = WeatherForecast(
            id = "wf-1",
            waypointId = waypoint.id,
            forecastTime = 200L,
            temperatureC = 8.0,
            windSpeedMs = 7.0,
            windDirectionDeg = 120,
            precipitationProbabilityPct = 35,
            precipitationIntensityMmH = null,
            pressureHpa = 1010.0,
            waveHeightM = 2.4,
            wavePeriodSeconds = 5.9,
            sourceType = "AGGREGATED",
            sourceName = "Mock Aggregator",
            lastUpdated = 150L,
            conditionStatus = WeatherConditionStatus.DANGEROUS,
            statusExplanation = "Mock API: Опасно из-за волн и периода.",
            isPartialData = true,
            partialDataExplanation = "Часть источников не вернула: интенсивность осадков."
        )

        val viewModel = WeatherDetailsViewModel(
            routeId = waypoint.routeId,
            waypointId = waypoint.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = waypoint.routeId,
                    userId = "user-1",
                    routeName = "Ладога",
                    geometry = emptyList(),
                    totalDistance = 1.0,
                    routeType = RouteType.WATER,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository(waypoint),
            getWaypointForecastBundle = GetWaypointForecastBundleUseCase(
                weatherRepository = FakeWeatherRepository(
                    WaypointForecastBundle(
                        waypointId = waypoint.id,
                        sourceForecasts = emptyList(),
                        aggregatedForecast = aggregated,
                        isStale = true,
                        message = "Показан последний сохраненный прогноз."
                    )
                )
            ),
            settingsRepository = FakeSettingsRepository(AppSettings())
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as WeatherDetailsUiState.Content
        assertEquals("Пирс", state.waypointName)
        assertEquals(RouteType.WATER, state.routeType)
        assertTrue(state.isStale)
        assertTrue(state.message!!.contains("последний сохраненный прогноз"))
        assertEquals("Mock API: Опасно из-за волн и периода.", state.statusExplanation)
        assertTrue(state.isMockData)
        assertTrue(state.hasPartialData)
        assertTrue(state.partialDataMessage!!.contains("интенсивность осадков"))
    }

    @Test
    fun `load forecast returns empty when no bundle data`() = runTest {
        val waypoint = Waypoint(
            id = "wp-2",
            routeId = "route-1",
            latitude = 60.0,
            longitude = 31.0,
            pointName = "Лагерь",
            estimatedArrivalTime = null,
            orderIndex = 0
        )

        val viewModel = WeatherDetailsViewModel(
            routeId = waypoint.routeId,
            waypointId = waypoint.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = waypoint.routeId,
                    userId = "user-1",
                    routeName = "Лес",
                    geometry = emptyList(),
                    totalDistance = 1.0,
                    routeType = RouteType.HIKING,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository(waypoint),
            getWaypointForecastBundle = GetWaypointForecastBundleUseCase(
                weatherRepository = FakeWeatherRepository(
                    WaypointForecastBundle(
                        waypointId = waypoint.id,
                        sourceForecasts = emptyList(),
                        aggregatedForecast = null
                    )
                )
            ),
            settingsRepository = FakeSettingsRepository(AppSettings())
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as WeatherDetailsUiState.Empty
        assertEquals("Лагерь", state.waypointName)
    }

    @Test
    fun `optional nullable fields do not mark partial data by themselves`() = runTest {
        val waypoint = Waypoint(
            id = "wp-3",
            routeId = "route-1",
            latitude = 60.0,
            longitude = 31.0,
            pointName = "Лес",
            estimatedArrivalTime = null,
            orderIndex = 0
        )
        val aggregated = WeatherForecast(
            id = "wf-3",
            waypointId = waypoint.id,
            forecastTime = 200L,
            temperatureC = 10.0,
            windSpeedMs = 4.0,
            windDirectionDeg = 90,
            precipitationProbabilityPct = 15,
            precipitationIntensityMmH = null,
            pressureHpa = 1012.0,
            waveHeightM = null,
            wavePeriodSeconds = null,
            sourceType = "AGGREGATED",
            sourceName = "Mock Aggregator",
            lastUpdated = 150L,
            conditionStatus = WeatherConditionStatus.FAVORABLE
        )

        val viewModel = WeatherDetailsViewModel(
            routeId = waypoint.routeId,
            waypointId = waypoint.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = waypoint.routeId,
                    userId = "user-1",
                    routeName = "Лес",
                    geometry = emptyList(),
                    totalDistance = 1.0,
                    routeType = RouteType.HIKING,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository(waypoint),
            getWaypointForecastBundle = GetWaypointForecastBundleUseCase(
                weatherRepository = FakeWeatherRepository(
                    WaypointForecastBundle(
                        waypointId = waypoint.id,
                        sourceForecasts = emptyList(),
                        aggregatedForecast = aggregated
                    )
                )
            ),
            settingsRepository = FakeSettingsRepository(AppSettings())
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as WeatherDetailsUiState.Content
        assertEquals(RouteType.HIKING, state.routeType)
        assertTrue(!state.hasPartialData)
        assertEquals(null, state.partialDataMessage)
    }

    @Test
    fun `backend source is not marked as mock data`() = runTest {
        val waypoint = Waypoint(
            id = "wp-4",
            routeId = "route-1",
            latitude = 60.0,
            longitude = 31.0,
            pointName = "Лес",
            estimatedArrivalTime = null,
            orderIndex = 0
        )
        val aggregated = WeatherForecast(
            id = "wf-4",
            waypointId = waypoint.id,
            forecastTime = 200L,
            temperatureC = 10.0,
            windSpeedMs = 4.0,
            windDirectionDeg = 90,
            precipitationProbabilityPct = 15,
            precipitationIntensityMmH = null,
            pressureHpa = 1012.0,
            sourceType = "AGGREGATED",
            sourceName = "Backend Aggregator",
            lastUpdated = 150L,
            conditionStatus = WeatherConditionStatus.FAVORABLE
        )

        val viewModel = WeatherDetailsViewModel(
            routeId = waypoint.routeId,
            waypointId = waypoint.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = waypoint.routeId,
                    userId = "user-1",
                    routeName = "Лес",
                    geometry = emptyList(),
                    totalDistance = 1.0,
                    routeType = RouteType.HIKING,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository(waypoint),
            getWaypointForecastBundle = GetWaypointForecastBundleUseCase(
                weatherRepository = FakeWeatherRepository(
                    WaypointForecastBundle(
                        waypointId = waypoint.id,
                        sourceForecasts = emptyList(),
                        aggregatedForecast = aggregated
                    )
                )
            ),
            settingsRepository = FakeSettingsRepository(AppSettings())
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value as WeatherDetailsUiState.Content
        assertFalse(state.isMockData)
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
        private val waypoint: Waypoint
    ) : WaypointsRepository {
        override suspend fun getWaypoints(routeId: String): List<Waypoint> = listOf(waypoint)
        override suspend fun getWaypointCount(routeId: String): Int = 1
        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? = waypoint
        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint = throw UnsupportedOperationException()
        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint = throw UnsupportedOperationException()
        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = throw UnsupportedOperationException()
        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? = throw UnsupportedOperationException()
        override suspend fun deleteWaypoint(routeId: String, waypointId: String) = Unit
    }

    private class FakeWeatherRepository(
        private val bundle: WaypointForecastBundle
    ) : WeatherRepository {
        override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? = bundle.aggregatedForecast
        override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle = bundle
        override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> = listOf(bundle)
        override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> = listOf(bundle)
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
