package com.example.myapplication.data.weather

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointCountByRouteId
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.RouteEntity
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.db.entity.WeatherForecastEntity
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.remote.api.ForecastApi
import com.example.myapplication.data.remote.dto.BackendWeatherForecastDto
import com.example.myapplication.data.remote.dto.ForecastProviderErrorResponseDto
import com.example.myapplication.data.remote.dto.ForecastByWaypointsRequestDto
import com.example.myapplication.data.remote.dto.WaypointForecastResponseDto
import com.example.myapplication.data.settings.AppSettings
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.weather.remote.BackendForecastDataSource
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomWeatherRepositoryTest {

    @Test
    fun `account mode does not generate mock forecast before refresh`() = runTest {
        val fixture = WeatherRepositoryFixture(
            user = UserProfile(id = "user-1", email = "user@example.com")
        )

        val bundle = fixture.repository.getForecastBundleByWaypointId("wp-1")

        assertNotNull(bundle)
        assertNull(bundle!!.aggregatedForecast)
        assertTrue(bundle.sourceForecasts.isEmpty())
        assertEquals(0, fixture.forecastApi.requests.size)
        assertTrue(fixture.weatherForecastDao.getByWaypointId("wp-1").isEmpty())
    }

    @Test
    fun `account refresh requests backend and stores returned forecast`() = runTest {
        val fixture = WeatherRepositoryFixture(
            user = UserProfile(id = "user-1", email = "user@example.com")
        )
        fixture.forecastApi.responses = listOf(
            WaypointForecastResponseDto(
                clientWaypointId = "wp-1",
                pointName = "Camp",
                latitude = 60.1,
                longitude = 30.2,
                estimatedArrivalTime = "2026-01-01T10:00:00Z",
                aggregatedForecast = BackendWeatherForecastDto(
                    id = "forecast-1",
                    waypointId = "server-wp-1",
                    forecastTime = "2026-01-01T10:00:00Z",
                    temperatureC = 7.0,
                    windSpeedMs = 4.0,
                    windDirectionDeg = 180.0,
                    precipitationProbabilityPct = 20,
                    precipitationIntensityMmH = 0.2,
                    pressureHpa = 1010.0,
                    sourceType = "AGGREGATED",
                    sourceName = "Backend Aggregator",
                    status = "FAVORABLE",
                    lastUpdated = "2026-01-01T09:00:00Z"
                )
            )
        )

        val bundles = fixture.repository.refreshForecastByRouteId("route-1")

        assertEquals(1, fixture.forecastApi.requests.size)
        assertEquals("wp-1", fixture.forecastApi.requests.single().waypoints.single().clientWaypointId)
        assertEquals(1, bundles.size)
        assertNotNull(bundles.single().aggregatedForecast)
        assertEquals(1, fixture.weatherForecastDao.getByWaypointId("wp-1").size)
    }

    @Test
    fun `account refresh keeps stored forecast when backend returns empty bundle`() = runTest {
        val fixture = WeatherRepositoryFixture(
            user = UserProfile(id = "user-1", email = "user@example.com")
        )
        fixture.weatherForecastDao.upsertAll(
            listOf(storedForecastEntity(id = "stored-forecast-1", waypointId = "wp-1"))
        )
        fixture.forecastApi.responses = listOf(
            WaypointForecastResponseDto(
                clientWaypointId = "wp-1",
                pointName = "Camp",
                latitude = 60.1,
                longitude = 30.2,
                estimatedArrivalTime = "2026-01-01T10:00:00Z",
                aggregatedForecast = null,
                forecastsBySource = emptyList(),
                providerErrors = listOf(
                    ForecastProviderErrorResponseDto(
                        sourceName = "Backend",
                        message = "empty forecast"
                    )
                )
            )
        )

        val bundles = fixture.repository.refreshForecastByRouteId("route-1")
        val stored = fixture.weatherForecastDao.getByWaypointId("wp-1")

        assertEquals(1, bundles.size)
        assertEquals("stored-forecast-1", bundles.single().aggregatedForecast?.id)
        assertTrue(bundles.single().isStale)
        assertEquals(1, stored.size)
        assertEquals("stored-forecast-1", stored.single().id)
    }

    @Test
    fun `guest mode keeps local mock forecast generation`() = runTest {
        val fixture = WeatherRepositoryFixture(user = GuestSession.profile())

        val bundle = fixture.repository.getForecastBundleByWaypointId("wp-1")

        assertNotNull(bundle?.aggregatedForecast)
        assertEquals(0, fixture.forecastApi.requests.size)
        assertTrue(fixture.weatherForecastDao.getByWaypointId("wp-1").isNotEmpty())
    }

    @Test
    fun `debug mode uses mock forecast for demo route even with account`() = runTest {
        val fixture = WeatherRepositoryFixture(
            user = UserProfile(id = "user-1", email = "user@example.com"),
            settings = AppSettings(demoDataEnabled = true)
        )

        val bundles = fixture.repository.refreshForecastByRouteId("route-1")

        assertEquals(0, fixture.forecastApi.requests.size)
        assertEquals(1, bundles.size)
        assertNotNull(bundles.single().aggregatedForecast)
        assertTrue(fixture.weatherForecastDao.getByWaypointId("wp-1").isNotEmpty())
    }

    @Test
    fun `debug mode still uses backend for normal route`() = runTest {
        val fixture = WeatherRepositoryFixture(
            user = UserProfile(id = "user-1", email = "user@example.com"),
            settings = AppSettings(demoDataEnabled = true)
        )
        fixture.routeDao.routes["route-custom"] = fixture.routeDao.routes.getValue("route-1")
            .copy(id = "route-custom")
        fixture.waypointDao.waypoints["wp-custom"] = fixture.waypointDao.waypoints.getValue("wp-1")
            .copy(id = "wp-custom", routeId = "route-custom")
        fixture.forecastApi.responses = listOf(
            WaypointForecastResponseDto(
                clientWaypointId = "wp-custom",
                pointName = "Camp",
                latitude = 60.1,
                longitude = 30.2,
                estimatedArrivalTime = "2026-01-01T10:00:00Z",
                aggregatedForecast = BackendWeatherForecastDto(
                    id = "forecast-custom",
                    waypointId = "server-wp-custom",
                    forecastTime = "2026-01-01T10:00:00Z",
                    temperatureC = 7.0,
                    windSpeedMs = 4.0,
                    windDirectionDeg = 180.0,
                    precipitationProbabilityPct = 20,
                    precipitationIntensityMmH = 0.2,
                    pressureHpa = 1010.0,
                    sourceType = "AGGREGATED",
                    sourceName = "Backend Aggregator",
                    status = "FAVORABLE",
                    lastUpdated = "2026-01-01T09:00:00Z"
                )
            )
        )

        fixture.repository.refreshForecastByRouteId("route-custom")

        assertEquals(1, fixture.forecastApi.requests.size)
        assertEquals("wp-custom", fixture.forecastApi.requests.single().waypoints.single().clientWaypointId)
    }

    private class WeatherRepositoryFixture(
        user: UserProfile,
        settings: AppSettings = AppSettings()
    ) {
        val routeDao = FakeRouteDao()
        val waypointDao = FakeWaypointDao()
        val weatherForecastDao = FakeWeatherForecastDao()
        val forecastApi = FakeForecastApi()
        val repository = RoomWeatherRepository(
            routeDao = routeDao,
            waypointDao = waypointDao,
            weatherForecastDao = weatherForecastDao,
            settingsRepository = FakeSettingsRepository(settings),
            authRepository = FakeAuthRepository(user),
            backendForecastDataSource = BackendForecastDataSource(forecastApi)
        )

        init {
            routeDao.routes["route-1"] = RouteEntity(
                id = "route-1",
                userId = user.id,
                routeName = "Test route",
                geometry = listOf(GeoPoint(60.1, 30.2)),
                totalDistance = 1.0,
                routeType = "HIKING",
                createdAt = 1_767_261_000_000L,
                updatedAt = 1_767_261_100_000L
            )
            waypointDao.waypoints["wp-1"] = WaypointEntity(
                id = "wp-1",
                routeId = "route-1",
                latitude = 60.1,
                longitude = 30.2,
                pointName = "Camp",
                estimatedArrivalTime = 1_767_261_600_000L,
                orderIndex = 1
            )
        }
    }

    private class FakeForecastApi : ForecastApi {
        val requests = mutableListOf<ForecastByWaypointsRequestDto>()
        var responses: List<WaypointForecastResponseDto> = emptyList()

        override suspend fun requestByWaypoints(
            request: ForecastByWaypointsRequestDto
        ): List<WaypointForecastResponseDto> {
            requests += request
            return responses
        }
    }

    private fun storedForecastEntity(
        id: String,
        waypointId: String
    ): WeatherForecastEntity {
        return WeatherForecastEntity(
            id = id,
            waypointId = waypointId,
            forecastTime = 1_767_261_600_000L,
            temperatureC = 6.0,
            windSpeedMs = 3.0,
            windDirectionDeg = 180,
            precipitationProbabilityPct = 10,
            precipitationIntensityMmH = null,
            pressureHpa = 1012.0,
            waveHeightM = null,
            wavePeriodSeconds = null,
            sourceType = "AGGREGATED",
            sourceName = "Stored Aggregator",
            lastUpdated = 1_767_261_000_000L,
            conditionStatus = "FAVORABLE",
            statusExplanation = null,
            isPartialData = false,
            partialDataExplanation = null
        )
    }

    private class FakeAuthRepository(user: UserProfile) : AuthRepository {
        private val state = MutableStateFlow<UserProfile?>(user)
        override val currentUser = state

        override suspend fun hasActiveSession(): Boolean = currentUser.value != null
        override suspend fun continueAsGuest(): Result<UserProfile> = Result.success(GuestSession.profile())
        override suspend fun login(email: String, password: String): Result<UserProfile> =
            Result.success(currentUser.value!!)
        override suspend fun register(email: String, password: String): Result<UserProfile> =
            Result.success(currentUser.value!!)
        override suspend fun updateCurrentUserProfile(user: UserProfile) {
            state.value = user
        }
        override suspend fun logout() {
            state.value = null
        }
    }

    private class FakeSettingsRepository(
        initialSettings: AppSettings
    ) : SettingsRepository {
        private val state = MutableStateFlow(initialSettings.copy(mockForecastMode = MockForecastMode.AUTO))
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

    private class FakeRouteDao : RouteDao {
        val routes = mutableMapOf<String, RouteEntity>()

        override suspend fun getRoutesByUserId(userId: String): List<RouteEntity> =
            routes.values.filter { route -> route.userId == userId }
        override suspend fun getRouteById(userId: String, routeId: String): RouteEntity? =
            routes[routeId]?.takeIf { route -> route.userId == userId }
        override suspend fun getRouteByRemoteId(userId: String, remoteId: String): RouteEntity? =
            routes.values.firstOrNull { route -> route.userId == userId && route.remoteId == remoteId }
        override suspend fun getRouteTypeById(routeId: String): String? = routes[routeId]?.routeType
        override suspend fun getRouteCountByUserId(userId: String): Int =
            routes.values.count { route -> route.userId == userId }
        override suspend fun upsert(route: RouteEntity) {
            routes[route.id] = route
        }
        override suspend fun upsertAll(routes: List<RouteEntity>) {
            routes.forEach { route -> upsert(route) }
        }
        override suspend fun touchRoute(routeId: String, updatedAt: Long) {
            routes[routeId] = routes[routeId]?.copy(updatedAt = updatedAt) ?: return
        }
        override suspend fun deleteByUserIdAndRouteId(userId: String, routeId: String) {
            if (routes[routeId]?.userId == userId) routes.remove(routeId)
        }
    }

    private class FakeWaypointDao : WaypointDao {
        val waypoints = mutableMapOf<String, WaypointEntity>()

        override suspend fun getWaypointsByRouteId(routeId: String): List<WaypointEntity> =
            waypoints.values.filter { waypoint -> waypoint.routeId == routeId }
                .sortedBy { waypoint -> waypoint.orderIndex }
        override suspend fun getWaypointCountByRouteId(routeId: String): Int =
            waypoints.values.count { waypoint -> waypoint.routeId == routeId }
        override suspend fun getWaypointCountsByRouteIds(routeIds: List<String>): List<WaypointCountByRouteId> =
            routeIds.map { routeId ->
                WaypointCountByRouteId(
                    routeId = routeId,
                    count = waypoints.values.count { waypoint -> waypoint.routeId == routeId }
                )
            }
        override suspend fun getWaypointByRouteIdAndId(
            routeId: String,
            waypointId: String
        ): WaypointEntity? = waypoints[waypointId]?.takeIf { waypoint -> waypoint.routeId == routeId }
        override suspend fun getWaypointById(waypointId: String): WaypointEntity? = waypoints[waypointId]
        override suspend fun getWaypointIdsByRouteId(routeId: String): List<String> =
            getWaypointsByRouteId(routeId).map { waypoint -> waypoint.id }
        override suspend fun upsert(waypoint: WaypointEntity) {
            waypoints[waypoint.id] = waypoint
        }
        override suspend fun upsertAll(waypoints: List<WaypointEntity>) {
            waypoints.forEach { waypoint -> upsert(waypoint) }
        }
        override suspend fun deleteByRouteIdAndWaypointId(routeId: String, waypointId: String) {
            if (waypoints[waypointId]?.routeId == routeId) waypoints.remove(waypointId)
        }
    }

    private class FakeWeatherForecastDao : WeatherForecastDao {
        private val forecasts = mutableListOf<WeatherForecastEntity>()

        override suspend fun getByWaypointId(waypointId: String): List<WeatherForecastEntity> =
            forecasts.filter { forecast -> forecast.waypointId == waypointId }
        override suspend fun getByRouteId(routeId: String): List<WeatherForecastEntity> = forecasts
        override suspend fun upsertAll(items: List<WeatherForecastEntity>) {
            val ids = items.map { item -> item.id }.toSet()
            forecasts.removeAll { forecast -> forecast.id in ids }
            forecasts += items
        }
        override suspend fun deleteByWaypointId(waypointId: String) {
            forecasts.removeAll { forecast -> forecast.waypointId == waypointId }
        }
        override suspend fun deleteByWaypointIds(waypointIds: List<String>) {
            forecasts.removeAll { forecast -> forecast.waypointId in waypointIds }
        }
    }
}
