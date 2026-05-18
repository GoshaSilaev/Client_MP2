package com.example.myapplication.data.local.seed

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint

class DemoSeedInitializer(
    private val routeDao: RouteDao,
    private val waypointDao: WaypointDao,
    private val settingsRepository: SettingsRepository
) {

    suspend fun ensureSeedForUser(userId: String) {
        val settings = settingsRepository.getSettings()
        if (!settings.demoDataEnabled) return

        val now = System.currentTimeMillis()
        val demoRoutes = exampleRoutes(userId = userId, now = now)
        demoRoutes.forEach { route -> ensureDemoRoute(userId, route) }

        demoRoutes.forEach { route ->
            val expectedWaypoints = exampleWaypoints(routeId = route.id, now = now)
                .map { waypoint -> waypoint.toEntity() }
            val expectedIds = expectedWaypoints.map { waypoint -> waypoint.id }.toSet()
            val existingWaypoints = waypointDao.getWaypointsByRouteId(route.id)
            val existingIds = existingWaypoints.map { waypoint -> waypoint.id }

            if (existingIds.toSet() != expectedIds) {
                existingIds.forEach { waypointId ->
                    waypointDao.deleteByRouteIdAndWaypointId(route.id, waypointId)
                }
                waypointDao.upsertAll(expectedWaypoints)
            } else {
                val existingById = existingWaypoints.associateBy { waypoint -> waypoint.id }
                val durationRepairs = expectedWaypoints.filter { expected ->
                    expected.estimatedDepartureTime != null &&
                        existingById[expected.id]?.estimatedDepartureTime == null
                }
                if (durationRepairs.isNotEmpty()) {
                    waypointDao.upsertAll(durationRepairs)
                }
            }
        }
    }

    private suspend fun ensureDemoRoute(userId: String, route: Route) {
        val existing = routeDao.getRouteById(userId, route.id)
        val shouldRepair = existing == null ||
            existing.remoteId != null ||
            existing.routeName != route.routeName ||
            existing.routeType != route.routeType.name
        if (shouldRepair) {
            routeDao.upsert(route.toEntity())
        }
    }

    private fun exampleRoutes(userId: String, now: Long): List<Route> {
        return listOf(
            Route(
                id = ROUTE_1,
                userId = userId,
                routeName = "Карельский трек",
                geometry = listOf(
                    GeoPoint(61.7865, 34.3469),
                    GeoPoint(61.7921, 34.4022),
                    GeoPoint(61.8110, 34.4558)
                ),
                totalDistance = 12.7,
                routeType = RouteType.HIKING,
                createdAt = now - 7_200_000,
                updatedAt = now - 1_800_000
            ),
            Route(
                id = ROUTE_2,
                userId = userId,
                routeName = "Ладожский берег",
                geometry = listOf(
                    GeoPoint(61.0022, 30.1155),
                    GeoPoint(61.0140, 30.1751),
                    GeoPoint(61.0285, 30.2282)
                ),
                totalDistance = 8.3,
                routeType = RouteType.WATER,
                createdAt = now - 12_600_000,
                updatedAt = now - 5_400_000
            ),
            Route(
                id = ROUTE_3,
                userId = userId,
                routeName = "Тест прогноза",
                geometry = listOf(
                    GeoPoint(59.9343, 30.3351),
                    GeoPoint(59.9508, 30.3609),
                    GeoPoint(59.9662, 30.3846)
                ),
                totalDistance = 5.2,
                routeType = RouteType.HIKING,
                createdAt = now - 16_200_000,
                updatedAt = now - 10_800_000
            )
        )
    }

    private fun exampleWaypoints(routeId: String, now: Long): List<Waypoint> {
        return when (routeId) {
            ROUTE_1 -> listOf(
                Waypoint(
                    id = "wp-route-1-start",
                    routeId = routeId,
                    latitude = 61.7865,
                    longitude = 34.3469,
                    pointName = "Старт",
                    estimatedArrivalTime = now + 1_800_000,
                    orderIndex = 0
                ),
                Waypoint(
                    id = "wp-route-1-viewpoint",
                    routeId = routeId,
                    latitude = 61.7921,
                    longitude = 34.4022,
                    pointName = "Смотровая точка",
                    estimatedArrivalTime = now + 7_200_000,
                    orderIndex = 1
                ),
                Waypoint(
                    id = "wp-route-1-camp",
                    routeId = routeId,
                    latitude = 61.8110,
                    longitude = 34.4558,
                    pointName = "Лагерь",
                    estimatedArrivalTime = now + 12_600_000,
                    estimatedDepartureTime = now + 41_400_000,
                    orderIndex = 2
                )
            )

            ROUTE_2 -> listOf(
                Waypoint(
                    id = "wp-route-2-pier",
                    routeId = routeId,
                    latitude = 61.0022,
                    longitude = 30.1155,
                    pointName = "Пирс",
                    estimatedArrivalTime = now + 2_400_000,
                    orderIndex = 0
                ),
                Waypoint(
                    id = "wp-route-2-cape",
                    routeId = routeId,
                    latitude = 61.0140,
                    longitude = 30.1751,
                    pointName = "Северный мыс",
                    estimatedArrivalTime = now + 8_100_000,
                    orderIndex = 1
                ),
                Waypoint(
                    id = "wp-route-2-bay",
                    routeId = routeId,
                    latitude = 61.0285,
                    longitude = 30.2282,
                    pointName = "Бухта",
                    estimatedArrivalTime = now + 12_300_000,
                    orderIndex = 2
                )
            )

            ROUTE_3 -> listOf(
                Waypoint(
                    id = "wp-route-3-start",
                    routeId = routeId,
                    latitude = 59.9343,
                    longitude = 30.3351,
                    pointName = "Городской старт",
                    estimatedArrivalTime = now + 1_200_000,
                    orderIndex = 0
                ),
                Waypoint(
                    id = "wp-route-3-park",
                    routeId = routeId,
                    latitude = 59.9508,
                    longitude = 30.3609,
                    pointName = "Парк",
                    estimatedArrivalTime = now + 4_800_000,
                    orderIndex = 1
                ),
                Waypoint(
                    id = "wp-route-3-finish",
                    routeId = routeId,
                    latitude = 59.9662,
                    longitude = 30.3846,
                    pointName = "Финиш",
                    estimatedArrivalTime = now + 9_000_000,
                    orderIndex = 2
                )
            )

            else -> emptyList()
        }
    }

    private companion object {
        const val ROUTE_1 = "route-1"
        const val ROUTE_2 = "route-2"
        const val ROUTE_3 = "route-3"
    }
}
