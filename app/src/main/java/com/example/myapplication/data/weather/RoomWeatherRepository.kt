package com.example.myapplication.data.weather

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.weather.remote.BackendForecastDataSource
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast

class RoomWeatherRepository(
    private val routeDao: RouteDao,
    private val waypointDao: WaypointDao,
    private val weatherForecastDao: WeatherForecastDao,
    private val authRepository: AuthRepository? = null,
    private val backendForecastDataSource: BackendForecastDataSource? = null
) : WeatherRepository {

    override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? {
        return getForecastBundleByWaypointId(waypointId)?.aggregatedForecast
    }

    override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? {
        waypointDao.getWaypointById(waypointId)
            ?: throw IllegalStateException("Точка маршрута не найдена")
        val stored = loadStoredForecasts(waypointId)
        return if (stored.isNotEmpty()) {
            toBundle(waypointId = waypointId, items = stored)
        } else {
            emptyBundle(
                waypointId = waypointId,
                message = "Прогноз еще не получен. Обнови прогноз маршрута."
            )
        }
    }

    override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> {
        val waypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
        if (waypointIds.isEmpty()) return emptyList()

        val storedForecastsByWaypointId = weatherForecastDao.getByRouteId(routeId)
            .map { entity -> entity.toDomain() }
            .groupBy { forecast -> forecast.waypointId }
        return waypointIds.map { waypointId ->
            val stored = storedForecastsByWaypointId[waypointId].orEmpty()
            if (stored.isNotEmpty()) {
                toBundle(waypointId = waypointId, items = stored)
            } else {
                emptyBundle(
                    waypointId = waypointId,
                    message = "Прогноз еще не получен. Обнови прогноз маршрута."
                )
            }
        }
    }

    override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> {
        val waypoints = waypointDao.getWaypointsByRouteId(routeId)
            .sortedBy { waypoint -> waypoint.orderIndex }
        if (waypoints.isEmpty()) return emptyList()
        if (!canRequestBackendForecasts()) {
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
        if (!canRequestBackendForecasts()) {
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

    private fun canRequestBackendForecasts(): Boolean {
        val currentUser = authRepository?.currentUser?.value ?: return false
        return !GuestSession.isGuest(currentUser) && backendForecastDataSource != null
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

    private suspend fun resolveRouteType(routeId: String): RouteType {
        val rawRouteType = routeDao.getRouteTypeById(routeId)
        return RouteType.values().firstOrNull { type -> type.name == rawRouteType }
            ?: RouteType.HIKING
    }
}
