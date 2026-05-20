package com.example.myapplication.data.weather

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.local.seed.DemoRoutes
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.weather.remote.BackendForecastDataSource
import com.example.myapplication.domain.weather.WeatherStatusExplainer
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import kotlin.math.absoluteValue

class RoomWeatherRepository(
    private val routeDao: RouteDao,
    private val waypointDao: WaypointDao,
    private val weatherForecastDao: WeatherForecastDao,
    private val settingsRepository: SettingsRepository? = null,
    private val authRepository: AuthRepository? = null,
    private val backendForecastDataSource: BackendForecastDataSource? = null
) : WeatherRepository {

    private val refreshIterationByWaypointId = mutableMapOf<String, Int>()

    override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? {
        return getForecastBundleByWaypointId(waypointId)?.aggregatedForecast
    }

    override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? {
        val waypoint = waypointDao.getWaypointById(waypointId)
            ?: throw IllegalStateException("Точка маршрута не найдена")
        val stored = loadStoredForecasts(waypointId)
        if (stored.isNotEmpty()) {
            return toBundle(waypointId = waypointId, items = stored)
        }
        if (shouldUseMockForecasts(waypoint.routeId)) {
            return createAndPersistMockBundle(waypoint = waypoint, refreshIteration = 0)
        }
        return emptyBundle(
            waypointId = waypointId,
            message = "Прогноз еще не получен. Обнови прогноз маршрута."
        )
    }

    override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> {
        val waypoints = waypointDao.getWaypointsByRouteId(routeId)
            .sortedBy { waypoint -> waypoint.orderIndex }
        if (waypoints.isEmpty()) return emptyList()

        val storedForecastsByWaypointId = weatherForecastDao.getByRouteId(routeId)
            .map { entity -> entity.toDomain() }
            .groupBy { forecast -> forecast.waypointId }
        val useMockForecasts = shouldUseMockForecasts(routeId)

        return waypoints.map { waypoint ->
            val stored = storedForecastsByWaypointId[waypoint.id].orEmpty()
            when {
                stored.isNotEmpty() -> toBundle(waypointId = waypoint.id, items = stored)
                useMockForecasts -> createAndPersistMockBundle(waypoint = waypoint, refreshIteration = 0)
                else -> emptyBundle(
                    waypointId = waypoint.id,
                    message = "Прогноз еще не получен. Обнови прогноз маршрута."
                )
            }
        }
    }

    override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> {
        val waypoints = waypointDao.getWaypointsByRouteId(routeId)
            .sortedBy { waypoint -> waypoint.orderIndex }
        if (waypoints.isEmpty()) return emptyList()
        if (shouldUseMockForecasts(routeId)) {
            return waypoints.map { waypoint ->
                createAndPersistMockBundle(
                    waypoint = waypoint,
                    refreshIteration = nextIteration(waypoint.id)
                )
            }
        }
        if (!canRequestBackendForecasts(routeId)) {
            return waypoints.map { waypoint ->
                loadStoredBundleOrFallback(
                    waypointId = waypoint.id,
                    message = "Прогноз обновляется через сервер после входа в аккаунт."
                )
            }
        }
        return refreshWaypointsFromBackend(routeId = routeId, waypointEntities = waypoints)
    }

    override suspend fun refreshForecastByWaypointId(
        routeId: String,
        waypointId: String
    ): WaypointForecastBundle? {
        val waypoint = waypointDao.getWaypointByRouteIdAndId(routeId, waypointId) ?: return null
        if (shouldUseMockForecasts(routeId)) {
            return createAndPersistMockBundle(
                waypoint = waypoint,
                refreshIteration = nextIteration(waypoint.id)
            )
        }
        if (!canRequestBackendForecasts(routeId)) {
            return loadStoredBundleOrFallback(
                waypointId = waypointId,
                message = "Прогноз обновляется через сервер после входа в аккаунт."
            )
        }
        return refreshWaypointsFromBackend(routeId = routeId, waypointEntities = listOf(waypoint))
            .firstOrNull()
    }

    private suspend fun refreshWaypointsFromBackend(
        routeId: String,
        waypointEntities: List<WaypointEntity>
    ): List<WaypointForecastBundle> {
        val dataSource = backendForecastDataSource
            ?: return waypointEntities.map { waypoint ->
                loadStoredBundleOrFallback(
                    waypointId = waypoint.id,
                    message = "Сервер прогноза не настроен."
                )
            }
        val waypoints = waypointEntities
            .sortedBy { waypoint -> waypoint.orderIndex }
            .map { waypoint -> waypoint.toDomain() }
        return runCatching {
            val remoteBundles = dataSource.requestForecastByWaypoints(
                waypoints = waypoints,
                routeType = resolveRouteType(routeId)
            )
            remoteBundles
                .filter { bundle -> bundle.hasForecastData() }
                .forEach { bundle -> persistBundle(bundle) }
            val bundlesByWaypointId = remoteBundles.associateBy { bundle -> bundle.waypointId }
            waypoints.map { waypoint ->
                val remoteBundle = bundlesByWaypointId[waypoint.id]
                when {
                    remoteBundle == null -> loadStoredBundleOrFallback(
                        waypointId = waypoint.id,
                        message = "Сервер не вернул прогноз для точки. Показана последняя сохраненная версия."
                    )

                    remoteBundle.hasForecastData() -> remoteBundle

                    else -> loadStoredBundleOrFallback(
                        waypointId = waypoint.id,
                        message = "Сервер вернул пустой прогноз для точки. Показана последняя сохраненная версия."
                    )
                }
            }
        }.getOrElse {
            waypoints.map { waypoint ->
                loadStoredBundleOrFallback(
                    waypointId = waypoint.id,
                    message = "Не удалось обновить прогноз через сервер. Показана последняя сохраненная версия."
                )
            }
        }
    }

    private suspend fun shouldUseMockForecasts(routeId: String): Boolean {
        if (!canRequestBackendForecasts(routeId)) return true
        return settingsRepository?.getSettings()?.demoDataEnabled == true &&
            DemoRoutes.isDemoRouteId(routeId)
    }

    private fun canRequestBackendForecasts(routeId: String): Boolean {
        val currentUser = authRepository?.currentUser?.value ?: return false
        return !GuestSession.isGuest(currentUser) &&
            backendForecastDataSource != null &&
            routeId.isNotBlank()
    }

    private fun WaypointForecastBundle.hasForecastData(): Boolean {
        return aggregatedForecast != null || sourceForecasts.isNotEmpty()
    }

    private suspend fun loadStoredBundleOrFallback(
        waypointId: String,
        message: String
    ): WaypointForecastBundle {
        val stored = loadStoredForecasts(waypointId)
        return if (stored.isNotEmpty()) {
            toBundle(
                waypointId = waypointId,
                items = stored,
                isStale = true,
                message = message
            )
        } else {
            emptyBundle(
                waypointId = waypointId,
                isStale = true,
                message = message
            )
        }
    }

    private fun emptyBundle(
        waypointId: String,
        isStale: Boolean = false,
        message: String? = null
    ): WaypointForecastBundle {
        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = emptyList(),
            aggregatedForecast = null,
            isStale = isStale,
            message = message
        )
    }

    private suspend fun loadStoredForecasts(waypointId: String): List<WeatherForecast> {
        return weatherForecastDao.getByWaypointId(waypointId).map { entity -> entity.toDomain() }
    }

    private suspend fun persistBundle(bundle: WaypointForecastBundle) {
        weatherForecastDao.deleteByWaypointId(bundle.waypointId)
        val entities = bundle.sourceForecasts.map { forecast -> forecast.toEntity() } +
            listOfNotNull(bundle.aggregatedForecast?.toEntity())
        if (entities.isNotEmpty()) {
            weatherForecastDao.upsertAll(entities)
        }
    }

    private fun toBundle(
        waypointId: String,
        items: List<WeatherForecast>,
        isStale: Boolean = false,
        message: String? = null
    ): WaypointForecastBundle {
        val aggregated = items.firstOrNull { forecast -> forecast.sourceType == "AGGREGATED" }
        val sources = items
            .filter { forecast -> forecast.sourceType != "AGGREGATED" }
            .sortedBy { forecast -> forecast.sourceName ?: forecast.id }
        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = sources,
            aggregatedForecast = aggregated,
            isStale = isStale,
            message = message
        )
    }

    private suspend fun createAndPersistMockBundle(
        waypoint: WaypointEntity,
        refreshIteration: Int
    ): WaypointForecastBundle {
        val routeType = resolveRouteType(waypoint.routeId)
        val forecast = createMockForecast(
            waypoint = waypoint,
            routeType = routeType,
            refreshIteration = refreshIteration
        )
        val bundle = WaypointForecastBundle(
            waypointId = waypoint.id,
            sourceForecasts = emptyList(),
            aggregatedForecast = WeatherStatusExplainer.attach(forecast),
            message = mockForecastMessage(waypoint)
        )
        persistBundle(bundle)
        return bundle
    }

    private fun createMockForecast(
        waypoint: WaypointEntity,
        routeType: RouteType,
        refreshIteration: Int
    ): WeatherForecast {
        val status = mockStatusForWaypoint(waypoint = waypoint, routeType = routeType)
        val template = mockTemplate(status = status, isWaterRoute = routeType == RouteType.WATER)
        val forecastTime = resolveMockForecastTime(
            now = System.currentTimeMillis(),
            estimatedArrivalTime = waypoint.estimatedArrivalTime
        )
        val hasWindow = waypoint.estimatedArrivalTime != null &&
            waypoint.estimatedDepartureTime != null &&
            waypoint.estimatedDepartureTime > waypoint.estimatedArrivalTime
        val stableJitter = ((waypoint.id.hashCode() + refreshIteration * 31).absoluteValue % 7) / 10.0

        return WeatherForecast(
            id = "mock-${waypoint.id}-aggregated-$refreshIteration",
            waypointId = waypoint.id,
            forecastTime = forecastTime,
            forecastWindowStart = waypoint.estimatedArrivalTime.takeIf { hasWindow },
            forecastWindowEnd = waypoint.estimatedDepartureTime.takeIf { hasWindow },
            worstForecastTime = forecastTime.takeIf { hasWindow },
            temperatureC = template.temperatureC + stableJitter,
            temperatureMinC = (template.temperatureC - 1.4).takeIf { hasWindow },
            temperatureMaxC = (template.temperatureC + 1.8).takeIf { hasWindow },
            windSpeedMs = template.windSpeedMs + stableJitter,
            windSpeedMinMs = (template.windSpeedMs - 1.2).coerceAtLeast(0.0).takeIf { hasWindow },
            windSpeedMaxMs = (template.windSpeedMs + 1.5).takeIf { hasWindow },
            windDirectionDeg = template.windDirectionDeg,
            precipitationProbabilityPct = template.precipitationProbabilityPct,
            precipitationProbabilityMaxPct = (template.precipitationProbabilityPct + 8)
                .coerceAtMost(100)
                .takeIf { hasWindow },
            precipitationIntensityMmH = template.precipitationIntensityMmH,
            precipitationIntensityMaxMmH = template.precipitationIntensityMmH
                ?.plus(1.2)
                ?.takeIf { hasWindow },
            pressureHpa = template.pressureHpa,
            waveHeightM = template.waveHeightM,
            wavePeriodSeconds = template.wavePeriodSeconds,
            sourceType = "AGGREGATED",
            sourceName = "Демо-прогноз",
            lastUpdated = System.currentTimeMillis(),
            conditionStatus = status,
            requestedLatitude = waypoint.latitude,
            requestedLongitude = waypoint.longitude,
            requestedArrivalTime = waypoint.estimatedArrivalTime,
            requestedDepartureTime = waypoint.estimatedDepartureTime,
            requestedRouteType = routeType
        )
    }

    private fun mockStatusForWaypoint(
        waypoint: WaypointEntity,
        routeType: RouteType
    ): WeatherConditionStatus {
        val marker = "${waypoint.id} ${waypoint.pointName}".lowercase()
        return when {
            marker.contains("danger") ||
                marker.contains("storm") ||
                marker.contains("bay") ||
                marker.contains("шторм") ||
                marker.contains("бухт") -> WeatherConditionStatus.DANGEROUS

            marker.contains("attention") ||
                marker.contains("viewpoint") ||
                marker.contains("cape") ||
                marker.contains("смотр") ||
                marker.contains("мыс") -> WeatherConditionStatus.ATTENTION

            routeType == RouteType.WATER && waypoint.orderIndex % 3 == 2 -> WeatherConditionStatus.DANGEROUS
            waypoint.orderIndex % 3 == 1 -> WeatherConditionStatus.ATTENTION
            else -> WeatherConditionStatus.FAVORABLE
        }
    }

    private fun mockTemplate(
        status: WeatherConditionStatus,
        isWaterRoute: Boolean
    ): MockWeatherTemplate {
        return when (status) {
            WeatherConditionStatus.FAVORABLE -> MockWeatherTemplate(
                temperatureC = 14.0,
                windSpeedMs = 6.0,
                windDirectionDeg = 95,
                precipitationProbabilityPct = 30,
                precipitationIntensityMmH = 0.8,
                pressureHpa = 1015.0,
                waveHeightM = 0.5.takeIf { isWaterRoute },
                wavePeriodSeconds = 3.4.takeIf { isWaterRoute }
            )

            WeatherConditionStatus.ATTENTION -> MockWeatherTemplate(
                temperatureC = 11.0,
                windSpeedMs = 13.4,
                windDirectionDeg = 122,
                precipitationProbabilityPct = 76,
                precipitationIntensityMmH = 5.4,
                pressureHpa = 1008.0,
                waveHeightM = 1.3.takeIf { isWaterRoute },
                wavePeriodSeconds = 4.7.takeIf { isWaterRoute }
            )

            WeatherConditionStatus.DANGEROUS -> MockWeatherTemplate(
                temperatureC = 8.2,
                windSpeedMs = 19.3,
                windDirectionDeg = 146,
                precipitationProbabilityPct = 84,
                precipitationIntensityMmH = 18.5,
                pressureHpa = 998.0,
                waveHeightM = 2.6.takeIf { isWaterRoute },
                wavePeriodSeconds = 6.1.takeIf { isWaterRoute }
            )
        }
    }

    private fun mockForecastMessage(waypoint: WaypointEntity): String? {
        return if (waypoint.estimatedArrivalTime == null) {
            "ETA не задано. Показано ближайшее доступное окно прогноза."
        } else {
            null
        }
    }

    private fun resolveMockForecastTime(
        now: Long,
        estimatedArrivalTime: Long?
    ): Long {
        val target = if (estimatedArrivalTime != null && estimatedArrivalTime > now) {
            estimatedArrivalTime
        } else {
            now + DEFAULT_MOCK_LEAD_MS
        }
        val remainder = target % HOUR_MS
        return if (remainder == 0L) target else target - remainder + HOUR_MS
    }

    private fun nextIteration(waypointId: String): Int {
        val next = (refreshIterationByWaypointId[waypointId] ?: 0) + 1
        refreshIterationByWaypointId[waypointId] = next
        return next
    }

    private suspend fun resolveRouteType(routeId: String): RouteType {
        val rawRouteType = routeDao.getRouteTypeById(routeId)
        return RouteType.values().firstOrNull { type -> type.name == rawRouteType }
            ?: RouteType.HIKING
    }

    private data class MockWeatherTemplate(
        val temperatureC: Double,
        val windSpeedMs: Double,
        val windDirectionDeg: Int,
        val precipitationProbabilityPct: Int,
        val precipitationIntensityMmH: Double?,
        val pressureHpa: Double,
        val waveHeightM: Double?,
        val wavePeriodSeconds: Double?
    )

    private companion object {
        const val HOUR_MS = 60 * 60 * 1000L
        const val DEFAULT_MOCK_LEAD_MS = 3 * HOUR_MS
    }
}
