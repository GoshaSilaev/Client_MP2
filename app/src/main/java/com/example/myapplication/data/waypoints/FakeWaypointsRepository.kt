package com.example.myapplication.data.waypoints

import com.example.myapplication.data.mock.MockScenarioCatalog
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

    override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint {
        delay(450)
        ensureSeedData(waypoint.routeId)
        val list = waypointsByRouteId.getOrPut(waypoint.routeId) { mutableListOf() }
        val index = list.indexOfFirst { saved -> saved.id == waypoint.id }

        return if (index >= 0) {
            list[index] = waypoint
            waypoint
        } else {
            list.add(waypoint)
            normalizeOrderIndexes(waypoint.routeId)
            list.first { saved -> saved.id == waypoint.id }
        }
    }

    override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint {
        val existing = getWaypointById(waypoint.routeId, waypoint.id)
            ?: throw IllegalStateException("Точка не найдена")
        return upsertWaypoint(existing.copy(
            latitude = waypoint.latitude,
            longitude = waypoint.longitude,
            pointName = waypoint.pointName,
            estimatedArrivalTime = waypoint.estimatedArrivalTime,
            orderIndex = waypoint.orderIndex
        ))
    }

    override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? {
        delay(320)
        ensureSeedData(routeId)
        normalizeOrderIndexes(routeId)
        val list = waypointsByRouteId[routeId] ?: return null
        val currentIndex = list.indexOfFirst { waypoint -> waypoint.id == waypointId }
        if (currentIndex < 0) return null

        val targetIndex = newIndex.coerceIn(0, list.lastIndex)
        if (targetIndex == currentIndex) {
            return list[currentIndex]
        }

        val moved = list.removeAt(currentIndex)
        list.add(targetIndex, moved)
        normalizeOrderIndexes(routeId)
        return waypointsByRouteId[routeId]
            ?.firstOrNull { waypoint -> waypoint.id == waypointId }
    }

    override suspend fun deleteWaypoint(routeId: String, waypointId: String) {
        delay(300)
        ensureSeedData(routeId)
        waypointsByRouteId[routeId]?.removeAll { waypoint -> waypoint.id == waypointId }
        normalizeOrderIndexes(routeId)
    }

    private fun ensureSeedData(routeId: String) {
        if (waypointsByRouteId.containsKey(routeId)) return
        waypointsByRouteId[routeId] = MockScenarioCatalog.seedWaypoints(
            routeId = routeId,
            now = System.currentTimeMillis()
        )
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
