package com.example.myapplication.data.waypoints

import com.example.myapplication.model.Waypoint
import kotlinx.coroutines.delay
import kotlin.random.Random

class FakeWaypointsRepository : WaypointsRepository {

    private val waypointsByRouteId = mutableMapOf<String, MutableList<Waypoint>>()

    override suspend fun getWaypoints(routeId: String): List<Waypoint> {
        delay(650)
        ensureSeedData(routeId)
        normalizeOrderIndexes(routeId)
        return waypointsByRouteId[routeId]
            .orEmpty()
            .sortedBy { waypoint -> waypoint.orderIndex }
    }

    override suspend fun getWaypointCount(routeId: String): Int {
        ensureSeedData(routeId)
        normalizeOrderIndexes(routeId)
        return waypointsByRouteId[routeId].orEmpty().size
    }

    override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? {
        delay(350)
        ensureSeedData(routeId)
        normalizeOrderIndexes(routeId)
        return waypointsByRouteId[routeId]
            ?.firstOrNull { waypoint -> waypoint.id == waypointId }
    }

    override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint {
        delay(450)
        ensureSeedData(routeId)
        normalizeOrderIndexes(routeId)

        val list = waypointsByRouteId.getOrPut(routeId) { mutableListOf() }
        val orderIndex = (list.maxOfOrNull { waypoint -> waypoint.orderIndex } ?: -1) + 1
        val now = System.currentTimeMillis()
        val waypoint = Waypoint(
            id = "wp-$routeId-$now",
            routeId = routeId,
            latitude = 59.90 + Random.nextDouble(-0.05, 0.05),
            longitude = 30.30 + Random.nextDouble(-0.05, 0.05),
            pointName = pointName?.takeIf { it.isNotBlank() } ?: "Точка ${orderIndex + 1}",
            estimatedArrivalTime = now + (orderIndex + 1) * 3_600_000L,
            orderIndex = orderIndex
        )

        list.add(waypoint)
        return waypoint
    }

    override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint {
        delay(450)
        ensureSeedData(waypoint.routeId)

        val list = waypointsByRouteId.getOrPut(waypoint.routeId) { mutableListOf() }
        val index = list.indexOfFirst { saved -> saved.id == waypoint.id }
        if (index == -1) throw IllegalStateException("Точка не найдена")

        list[index] = waypoint
        return waypoint
    }

    override suspend fun deleteWaypoint(routeId: String, waypointId: String) {
        delay(300)
        ensureSeedData(routeId)
        waypointsByRouteId[routeId]?.removeAll { waypoint -> waypoint.id == waypointId }
        normalizeOrderIndexes(routeId)
    }

    private fun ensureSeedData(routeId: String) {
        if (waypointsByRouteId.containsKey(routeId)) return

        val now = System.currentTimeMillis()
        val seed = when (routeId) {
            "route-1" -> mutableListOf(
                Waypoint(
                    id = "wp-route-1-1",
                    routeId = routeId,
                    latitude = 61.7865,
                    longitude = 34.3469,
                    pointName = "Старт",
                    estimatedArrivalTime = now + 1_800_000,
                    orderIndex = 0
                ),
                Waypoint(
                    id = "wp-route-1-2",
                    routeId = routeId,
                    latitude = 61.7921,
                    longitude = 34.4022,
                    pointName = "Смотровая точка",
                    estimatedArrivalTime = now + 7_200_000,
                    orderIndex = 1
                ),
                Waypoint(
                    id = "wp-route-1-empty",
                    routeId = routeId,
                    latitude = 61.8110,
                    longitude = 34.4558,
                    pointName = "Лагерь",
                    estimatedArrivalTime = now + 12_600_000,
                    orderIndex = 2
                )
            )

            "route-2" -> mutableListOf(
                Waypoint(
                    id = "wp-route-2-1",
                    routeId = routeId,
                    latitude = 61.0022,
                    longitude = 30.1155,
                    pointName = "Пирс",
                    estimatedArrivalTime = now + 2_400_000,
                    orderIndex = 0
                ),
                Waypoint(
                    id = "wp-route-2-error",
                    routeId = routeId,
                    latitude = 61.0140,
                    longitude = 30.1751,
                    pointName = "Северный мыс",
                    estimatedArrivalTime = now + 8_100_000,
                    orderIndex = 1
                )
            )

            else -> mutableListOf()
        }
        waypointsByRouteId[routeId] = seed
    }

    private fun normalizeOrderIndexes(routeId: String) {
        val list = waypointsByRouteId[routeId] ?: return
        val normalized = list
            .sortedBy { waypoint -> waypoint.orderIndex }
            .mapIndexed { index, waypoint ->
                if (waypoint.orderIndex == index) waypoint else waypoint.copy(orderIndex = index)
            }
            .toMutableList()

        waypointsByRouteId[routeId] = normalized
    }
}
