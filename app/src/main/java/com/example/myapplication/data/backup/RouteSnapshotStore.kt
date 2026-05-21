package com.example.myapplication.data.backup

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.RouteDeletionDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.sync.SyncSnapshotSummary

class RouteSnapshotStore(
    private val routeDao: RouteDao,
    private val routeDeletionDao: RouteDeletionDao,
    private val waypointDao: WaypointDao,
    private val weatherForecastDao: WeatherForecastDao
) {

    suspend fun buildSnapshot(userId: String): RouteBackupSnapshot {
        val routes = routeDao.getRoutesByUserId(userId).map { entity -> entity.toDomain() }
        return RouteBackupSnapshot(
            exportedAt = System.currentTimeMillis(),
            sourceUserId = userId,
            routes = routes.map { route ->
                val waypoints = waypointDao.getWaypointsByRouteId(route.id)
                    .sortedBy { entity -> entity.orderIndex }
                    .map { entity -> entity.toDomain() }
                val forecastsByWaypointId = weatherForecastDao.getByRouteId(route.id)
                    .map { entity -> entity.toDomain() }
                    .groupBy { forecast -> forecast.waypointId }

                RouteBackupRoute(
                    route = route,
                    waypoints = waypoints.map { waypoint ->
                        RouteBackupWaypoint(
                            waypoint = waypoint,
                            forecasts = forecastsByWaypointId[waypoint.id]
                                .orEmpty()
                                .sortedBy { forecast -> forecast.forecastTime }
                        )
                    }
                )
            }
        )
    }

    suspend fun importSnapshot(
        userId: String,
        snapshot: RouteBackupSnapshot
    ) {
        val importedRouteIds = snapshot.routes.map { item -> item.route.id }.toSet()
        val importStartedAt = System.currentTimeMillis()
        val existingRoutes = routeDao.getRoutesByUserId(userId)
        existingRoutes
            .filterNot { route -> importedRouteIds.contains(route.id) }
            .forEach { route ->
                if (route.remoteId != null && route.remoteUpdatedAt != null) {
                    routeDeletionDao.upsert(
                        RouteDeletionEntity(
                            clientRouteId = route.syncClientId ?: route.id,
                            userId = userId,
                            remoteRouteId = route.remoteId,
                            baseUpdatedAt = route.remoteUpdatedAt,
                            deletedAt = importStartedAt
                        )
                    )
                }
                routeDao.deleteByUserIdAndRouteId(userId, route.id)
            }

        snapshot.routes.forEach { routeItem ->
            val routeId = routeItem.route.id
            routeDeletionDao.deleteByUserIdAndClientRouteId(
                userId = userId,
                clientRouteId = routeId
            )
            routeItem.route.remoteId?.let { remoteRouteId ->
                routeDeletionDao.deleteByUserIdAndRemoteRouteId(
                    userId = userId,
                    remoteRouteId = remoteRouteId
                )
            }
            val existingWaypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
            val importedWaypointIds = routeItem.waypoints.map { item -> item.waypoint.id }.toSet()

            existingWaypointIds
                .filterNot { waypointId -> importedWaypointIds.contains(waypointId) }
                .forEach { waypointId ->
                    waypointDao.deleteByRouteIdAndWaypointId(routeId, waypointId)
                }

            routeDao.upsert(routeItem.route.copy(userId = userId).toEntity())

            val sortedWaypointItems = routeItem.waypoints
                .sortedBy { item -> item.waypoint.orderIndex }
            val normalizedWaypoints = sortedWaypointItems
                .mapIndexed { index, item ->
                    item.waypoint.copy(
                        routeId = routeId,
                        orderIndex = index
                    )
                }
            waypointDao.upsertAll(normalizedWaypoints.map { waypoint -> waypoint.toEntity() })

            sortedWaypointItems.forEachIndexed { index, item ->
                val waypointId = item.waypoint.id
                weatherForecastDao.deleteByWaypointId(waypointId)
                val importedForecasts = item.forecasts.map { forecast ->
                    forecast.copy(waypointId = normalizedWaypoints[index].id)
                }
                if (importedForecasts.isNotEmpty()) {
                    weatherForecastDao.upsertAll(importedForecasts.map { forecast -> forecast.toEntity() })
                }
            }
        }
    }

    fun summarize(snapshot: RouteBackupSnapshot): SyncSnapshotSummary {
        val routeCount = snapshot.routes.size
        val waypointCount = snapshot.routes.sumOf { item -> item.waypoints.size }
        val forecastCount = snapshot.routes.sumOf { item ->
            item.waypoints.sumOf { waypointItem -> waypointItem.forecasts.size }
        }
        var latestContentTimestamp = snapshot.routes.maxOfOrNull { item -> item.route.updatedAt }
        snapshot.routes.forEach { routeItem ->
            routeItem.waypoints.forEach { waypointItem ->
                waypointItem.forecasts.forEach { forecast ->
                    latestContentTimestamp = maxOf(
                        latestContentTimestamp ?: forecast.lastUpdated,
                        forecast.lastUpdated
                    )
                }
            }
        }
        return SyncSnapshotSummary(
            routeCount = routeCount,
            waypointCount = waypointCount,
            forecastCount = forecastCount,
            latestContentTimestamp = latestContentTimestamp
        )
    }
}
