package com.example.myapplication.data.waypoints

import com.example.myapplication.model.Waypoint

interface WaypointsRepository {
    suspend fun getWaypoints(routeId: String): List<Waypoint>
    suspend fun getWaypointCount(routeId: String): Int
    suspend fun getWaypointCounts(routeIds: List<String>): Map<String, Int> {
        if (routeIds.isEmpty()) return emptyMap()
        return routeIds.associateWith { routeId -> getWaypointCount(routeId) }
    }
    suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint?
    suspend fun createWaypoint(routeId: String, pointName: String? = null): Waypoint
    suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint
    suspend fun updateWaypoint(waypoint: Waypoint): Waypoint
    suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint?
    suspend fun deleteWaypoint(routeId: String, waypointId: String)
}
