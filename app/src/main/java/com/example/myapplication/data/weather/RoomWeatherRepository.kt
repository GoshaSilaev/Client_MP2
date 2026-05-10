package com.example.myapplication.data.weather

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.mock.MockForecastScenario
import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.weather.contract.WaypointForecastRequest
import com.example.myapplication.data.weather.contract.toDomainBundle
import com.example.myapplication.data.weather.mock.MockWeatherContractFactory
import com.example.myapplication.data.weather.remote.BackendForecastDataSource
import com.example.myapplication.domain.weather.MockForecastTimeResolution
import com.example.myapplication.domain.weather.MockForecastTimeResolver
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast

class RoomWeatherRepository(
    private val routeDao: RouteDao,
    private val waypointDao: WaypointDao,
    private val weatherForecastDao: WeatherForecastDao,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository? = null,
    private val backendForecastDataSource: BackendForecastDataSource? = null,
    private val mockWeatherContractFactory: MockWeatherContractFactory = MockWeatherContractFactory()
) : WeatherRepository {

    private val refreshIterationByWaypointId = mutableMapOf<String, Int>()

    override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? {
        return getForecastBundleByWaypointId(waypointId)?.aggregatedForecast
    }

    override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? {
        val waypoint = waypointDao.getWaypointById(waypointId)
            ?: throw IllegalStateException("Точка маршрута не найдена")
        val stored = loadStoredForecasts(waypointId)
        if (shouldUseBackendForecasts(waypoint.routeId)) {
            return if (stored.isNotEmpty()) {
                toBundle(waypointId = waypointId, items = stored)
            } else {
                WaypointForecastBundle(
                    waypointId = waypointId,
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null,
                    message = "Прогноз еще не получен. Обнови прогноз маршрута."
                )
            }
        }

        val routeType = resolveRouteType(waypoint.routeId)
        val timing = MockForecastTimeResolver.resolve(
            now = System.currentTimeMillis(),
            estimatedArrivalTime = waypoint.estimatedArrivalTime
        )
        val mockMode = currentMockMode()
        val scenario = resolveScenario(waypointId, mockMode)
        when (scenario) {
            MockForecastScenario.ERROR -> {
                if (stored.isNotEmpty()) {
                    return toBundle(
                        waypointId = waypointId,
                        items = stored,
                        isStale = true,
                        message = "Показан последний сохраненный прогноз. Обновление сейчас недоступно."
                    )
                }
                throw IllegalStateException("Демо-ошибка загрузки прогноза")
            }
            MockForecastScenario.EMPTY -> {
                weatherForecastDao.deleteByWaypointId(waypointId)
                return WaypointForecastBundle(
                    waypointId = waypointId,
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null
                )
            }

            else -> Unit
        }

        if (stored.isNotEmpty() && mockMode == MockForecastMode.AUTO) {
            return toBundle(
                waypointId = waypointId,
                items = stored,
                message = timing.message
            )
        }

        val iteration = refreshIterationByWaypointId[waypointId] ?: 0
        val generated = createBundleForWaypoint(
            waypoint = waypoint,
            routeType = routeType,
            timing = timing,
            refreshIteration = iteration,
            scenario = scenario
        )
        persistBundle(generated)
        return generated
    }

    override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> {
        val waypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
        if (waypointIds.isEmpty()) return emptyList()
        if (shouldUseBackendForecasts(routeId)) {
            val storedForecastsByWaypointId = weatherForecastDao.getByRouteId(routeId)
                .map { entity -> entity.toDomain() }
                .groupBy { forecast -> forecast.waypointId }
            return waypointIds.map { waypointId ->
                val stored = storedForecastsByWaypointId[waypointId].orEmpty()
                if (stored.isNotEmpty()) {
                    toBundle(waypointId = waypointId, items = stored)
                } else {
                    WaypointForecastBundle(
                        waypointId = waypointId,
                        sourceForecasts = emptyList(),
                        aggregatedForecast = null,
                        message = "Прогноз еще не получен. Обнови прогноз маршрута."
                    )
                }
            }
        }
        return waypointIds.map { waypointId ->
            runCatching {
                getForecastBundleByWaypointId(waypointId)
            }.getOrElse { error ->
                WaypointForecastBundle(
                    waypointId = waypointId,
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null,
                    isStale = true,
                    message = error.message ?: "Не удалось загрузить прогноз"
                )
            } ?: WaypointForecastBundle(
                waypointId = waypointId,
                sourceForecasts = emptyList(),
                aggregatedForecast = null
            )
        }
    }

    override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> {
        val waypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
        if (waypointIds.isEmpty()) return emptyList()

        val remoteRefresh = refreshRouteFromBackendIfAvailable(routeId = routeId)
        if (remoteRefresh != null) return remoteRefresh

        val mockMode = currentMockMode()
        val routeType = resolveRouteType(routeId)

        val refreshed = mutableListOf<WaypointForecastBundle>()
        waypointIds.forEach { waypointId ->
            val waypoint = waypointDao.getWaypointById(waypointId)
            val scenario = resolveScenario(waypointId, mockMode)
            when (scenario) {
                MockForecastScenario.ERROR -> {
                    refreshed += loadStoredBundleOrFallback(
                        waypointId = waypointId,
                        message = "Не удалось обновить прогноз. Показана последняя сохраненная версия."
                    )
                }
                MockForecastScenario.EMPTY -> {
                    weatherForecastDao.deleteByWaypointId(waypointId)
                    refreshed += WaypointForecastBundle(
                        waypointId = waypointId,
                        sourceForecasts = emptyList(),
                        aggregatedForecast = null
                    )
                }

                else -> {
                    if (waypoint == null) {
                        refreshed += WaypointForecastBundle(
                            waypointId = waypointId,
                            sourceForecasts = emptyList(),
                            aggregatedForecast = null,
                            isStale = true,
                            message = "Точка маршрута не найдена"
                        )
                        return@forEach
                    }
                    val iteration = nextIteration(waypointId)
                    val bundle = createBundleForWaypoint(
                        waypoint = waypoint,
                        routeType = routeType,
                        timing = MockForecastTimeResolver.resolve(
                            now = System.currentTimeMillis(),
                            estimatedArrivalTime = waypoint.estimatedArrivalTime
                        ),
                        refreshIteration = iteration,
                        scenario = scenario
                    )
                    persistBundle(bundle)
                    refreshed += bundle
                }
            }
        }

        return refreshed
    }

    override suspend fun refreshForecastByWaypointId(
        routeId: String,
        waypointId: String
    ): WaypointForecastBundle? {
        val waypoint = waypointDao.getWaypointByRouteIdAndId(routeId, waypointId) ?: return null

        val remoteRefresh = refreshWaypointsFromBackendIfAvailable(listOf(waypoint))
        if (remoteRefresh != null) return remoteRefresh.firstOrNull()

        val mockMode = currentMockMode()
        val routeType = resolveRouteType(routeId)
        val scenario = resolveScenario(waypointId, mockMode)
        val bundle = when (scenario) {
            MockForecastScenario.ERROR -> loadStoredBundleOrFallback(
                waypointId = waypointId,
                message = "Не удалось обновить прогноз. Показана последняя сохраненная версия."
            )

            MockForecastScenario.EMPTY -> {
                weatherForecastDao.deleteByWaypointId(waypointId)
                WaypointForecastBundle(
                    waypointId = waypointId,
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null
                )
            }

            else -> createBundleForWaypoint(
                waypoint = waypoint,
                routeType = routeType,
                timing = MockForecastTimeResolver.resolve(
                    now = System.currentTimeMillis(),
                    estimatedArrivalTime = waypoint.estimatedArrivalTime
                ),
                refreshIteration = nextIteration(waypointId),
                scenario = scenario
            ).also { generated -> persistBundle(generated) }
        }
        return bundle
    }

    private suspend fun refreshRouteFromBackendIfAvailable(routeId: String): List<WaypointForecastBundle>? {
        val waypoints = waypointDao.getWaypointsByRouteId(routeId)
            .sortedBy { waypoint -> waypoint.orderIndex }
        return refreshWaypointsFromBackendIfAvailable(waypoints)
    }

    private suspend fun refreshWaypointsFromBackendIfAvailable(
        waypointEntities: List<WaypointEntity>
    ): List<WaypointForecastBundle>? {
        val routeId = waypointEntities.firstOrNull()?.routeId ?: return emptyList()
        if (!shouldUseBackendForecasts(routeId)) return null

        val currentUser = authRepository?.currentUser?.value ?: return null
        if (GuestSession.isGuest(currentUser)) return null
        val dataSource = backendForecastDataSource ?: return null

        val waypoints = waypointEntities
            .sortedBy { waypoint -> waypoint.orderIndex }
            .map { waypoint -> waypoint.toDomain() }
        if (waypoints.isEmpty()) return emptyList()

        return runCatching {
            val routeType = resolveRouteType(routeId)
            val remoteBundles = dataSource.requestForecastByWaypoints(
                waypoints = waypoints,
                routeType = routeType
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
                        message = "Backend не вернул прогноз для точки. Показана последняя сохраненная версия."
                    )

                    remoteBundle.hasForecastData() -> remoteBundle

                    else -> loadStoredBundleOrFallback(
                        waypointId = waypoint.id,
                        message = "Backend вернул пустой прогноз для точки. Показана последняя сохраненная версия."
                    )
                }
            }
        }.getOrElse {
            waypoints.map { waypoint ->
                loadStoredBundleOrFallback(
                    waypointId = waypoint.id,
                    message = "Не удалось обновить прогноз через backend. Показана последняя сохраненная версия."
                )
            }
        }
    }

    private suspend fun shouldUseBackendForecasts(routeId: String): Boolean {
        val currentUser = authRepository?.currentUser?.value ?: return false
        if (GuestSession.isGuest(currentUser) || backendForecastDataSource == null) return false
        val debugMode = settingsRepository.getSettings().demoDataEnabled
        return !(debugMode && MockScenarioCatalog.isDemoRouteId(routeId))
    }

    private fun WaypointForecastBundle.hasForecastData(): Boolean {
        return aggregatedForecast != null || sourceForecasts.isNotEmpty()
    }

    private suspend fun loadStoredBundleOrFallback(
        waypointId: String,
        message: String
    ): WaypointForecastBundle {
        val stored = loadStoredForecasts(waypointId)
        if (stored.isNotEmpty()) {
            return toBundle(
                waypointId = waypointId,
                items = stored,
                isStale = true,
                message = message
            )
        }
        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = emptyList(),
            aggregatedForecast = null,
            isStale = true,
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

    private suspend fun createBundleForWaypoint(
        waypoint: WaypointEntity,
        routeType: RouteType,
        timing: MockForecastTimeResolution,
        refreshIteration: Int,
        scenario: MockForecastScenario
    ): WaypointForecastBundle {
        val request = WaypointForecastRequest(
            waypointId = waypoint.id,
            latitude = waypoint.latitude,
            longitude = waypoint.longitude,
            routeType = routeType,
            estimatedArrivalTime = waypoint.estimatedArrivalTime,
            estimatedDepartureTime = waypoint.estimatedDepartureTime,
            forecastTime = timing.forecastTime,
            requestedAt = System.currentTimeMillis()
        )
        val response = mockWeatherContractFactory.createWaypointForecastResponse(
            request = request,
            scenario = scenario,
            refreshIteration = refreshIteration,
            message = timing.message
        )
        return response.toDomainBundle()
    }

    private fun nextIteration(waypointId: String): Int {
        val next = (refreshIterationByWaypointId[waypointId] ?: 0) + 1
        refreshIterationByWaypointId[waypointId] = next
        return next
    }

    private suspend fun currentMockMode(): MockForecastMode {
        return settingsRepository.getSettings().mockForecastMode
    }

    private fun resolveScenario(
        waypointId: String,
        mode: MockForecastMode
    ): MockForecastScenario {
        return MockScenarioCatalog.resolveScenario(waypointId, mode)
    }

    private suspend fun resolveRouteType(routeId: String): RouteType {
        val rawRouteType = routeDao.getRouteTypeById(routeId)
        return RouteType.values().firstOrNull { type ->
            type.name == rawRouteType
        } ?: RouteType.HIKING
    }
}
