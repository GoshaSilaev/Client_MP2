package com.example.myapplication.data.waypoints

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.model.Waypoint
import kotlin.random.Random

class RoomWaypointsRepository(
    private val waypointDao: WaypointDao,
    private val routeDao: RouteDao
) : WaypointsRepository {

    override suspend fun getWaypoints(routeId: String): List<Waypoint> {
        normalizeOrderIndexes(routeId)
        return waypointDao.getWaypointsByRouteId(routeId).map { entity -> entity.toDomain() }
    }

    override suspend fun getWaypointCount(routeId: String): Int {
        return waypointDao.getWaypointCountByRouteId(routeId)
    }

    override suspend fun getWaypointCounts(routeIds: List<String>): Map<String, Int> {
        if (routeIds.isEmpty()) return emptyMap()
        return waypointDao.getWaypointCountsByRouteIds(routeIds)
            .associate { item -> item.routeId to item.count }
    }

    override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? {
        normalizeOrderIndexes(routeId)
        return waypointDao.getWaypointByRouteIdAndId(routeId, waypointId)?.toDomain()
    }

    override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint {
        val orderIndex = waypointDao.getWaypointCountByRouteId(routeId)
        val now = System.currentTimeMillis()
        val created = Waypoint(
            id = "wp-$routeId-$now",
            routeId = routeId,
            latitude = 59.90 + Random.nextDouble(-0.05, 0.05),
            longitude = 30.30 + Random.nextDouble(-0.05, 0.05),
            pointName = pointName?.takeIf { it.isNotBlank() } ?: "Точка ${orderIndex + 1}",
            estimatedArrivalTime = now + (orderIndex + 1) * 3_600_000L,
            orderIndex = orderIndex
        )
        waypointDao.upsert(created.toEntity())
        touchRoute(routeId)
        return created
    }

    override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint {
        waypointDao.upsert(waypoint.toEntity())
        normalizeOrderIndexes(waypoint.routeId)
        touchRoute(waypoint.routeId)
        return waypointDao.getWaypointByRouteIdAndId(waypoint.routeId, waypoint.id)
            ?.toDomain()
            ?: waypoint
    }

    override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint {
        val existing = waypointDao.getWaypointByRouteIdAndId(waypoint.routeId, waypoint.id)
            ?: throw IllegalStateException("Точка не найдена")
        return upsertWaypoint(
            existing.toDomain().copy(
                latitude = waypoint.latitude,
                longitude = waypoint.longitude,
                pointName = waypoint.pointName,
                estimatedArrivalTime = waypoint.estimatedArrivalTime,
                orderIndex = waypoint.orderIndex
            )
        )
    }

    override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? {
        val sorted = waypointDao.getWaypointsByRouteId(routeId)
            .sortedBy { entity -> entity.orderIndex }
            .toMutableList()
        val currentIndex = sorted.indexOfFirst { entity -> entity.id == waypointId }
        if (currentIndex < 0) return null

        val targetIndex = newIndex.coerceIn(0, sorted.lastIndex)
        if (targetIndex == currentIndex) {
            return sorted[currentIndex].toDomain()
        }

        val moved = sorted.removeAt(currentIndex)
        sorted.add(targetIndex, moved)

        waypointDao.upsertAll(
            sorted.mapIndexed { index, entity ->
                if (entity.orderIndex == index) entity else entity.copy(orderIndex = index)
            }
        )
        touchRoute(routeId)

        return waypointDao.getWaypointByRouteIdAndId(routeId, waypointId)?.toDomain()
    }

    override suspend fun deleteWaypoint(routeId: String, waypointId: String) {
        waypointDao.deleteByRouteIdAndWaypointId(routeId, waypointId)
        normalizeOrderIndexes(routeId)
        touchRoute(routeId)
    }

    private suspend fun normalizeOrderIndexes(routeId: String) {
        val sorted = waypointDao.getWaypointsByRouteId(routeId)
            .sortedBy { entity -> entity.orderIndex }
        if (sorted.isEmpty()) return

        val normalized = sorted.mapIndexed { index, entity ->
            if (entity.orderIndex == index) entity else entity.copy(orderIndex = index)
        }
        if (normalized != sorted) {
            waypointDao.upsertAll(normalized)
        }
    }

    private suspend fun touchRoute(routeId: String) {
        routeDao.touchRoute(routeId = routeId, updatedAt = System.currentTimeMillis())
    }
}
