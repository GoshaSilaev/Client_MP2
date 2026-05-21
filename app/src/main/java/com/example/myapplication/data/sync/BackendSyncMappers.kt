package com.example.myapplication.data.sync

import com.example.myapplication.data.backup.RouteBackupRoute
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.remote.BackendGeometryMapper
import com.example.myapplication.data.remote.BackendTime
import com.example.myapplication.data.remote.toRouteType
import com.example.myapplication.data.remote.dto.RouteResponseDto
import com.example.myapplication.data.remote.dto.SyncRouteDeleteRequestDto
import com.example.myapplication.data.remote.dto.SyncRouteUpsertRequestDto
import com.example.myapplication.data.remote.dto.WaypointRequestDto
import com.example.myapplication.data.remote.dto.WaypointResponseDto
import com.example.myapplication.model.Route
import com.example.myapplication.model.Waypoint

fun RouteBackupRoute.toSyncUpsertRequestDto(): SyncRouteUpsertRequestDto {
    return SyncRouteUpsertRequestDto(
        clientRouteId = route.id,
        routeId = route.remoteId,
        baseUpdatedAt = route.remoteUpdatedAt?.let(BackendTime::formatMillis),
        routeName = route.routeName,
        routeType = route.routeType.name,
        geometry = BackendGeometryMapper.encode(route.geometry),
        totalDistance = route.totalDistance,
        waypoints = waypoints
            .sortedBy { item -> item.waypoint.orderIndex }
            .map { item -> item.waypoint.toWaypointRequestDto(route) }
    )
}

fun RouteDeletionEntity.toSyncDeleteRequestDto(): SyncRouteDeleteRequestDto {
    return SyncRouteDeleteRequestDto(
        clientRouteId = clientRouteId,
        routeId = remoteRouteId,
        baseUpdatedAt = BackendTime.formatMillis(baseUpdatedAt)
    )
}

private fun Waypoint.toWaypointRequestDto(route: Route): WaypointRequestDto {
    return WaypointRequestDto(
        id = id.takeUnless { waypointId ->
            route.isSynced && waypointId.isGeneratedLocalWaypointId(route.id)
        },
        latitude = latitude,
        longitude = longitude,
        pointName = pointName,
        estimatedArrivalTime = BackendTime.formatMillis(
            estimatedArrivalTime ?: System.currentTimeMillis()
        ),
        estimatedDepartureTime = estimatedDepartureTime?.let(BackendTime::formatMillis),
        orderIndex = orderIndex
    )
}

private val Route.isSynced: Boolean
    get() = remoteId != null

private fun String.isGeneratedLocalWaypointId(routeId: String): Boolean {
    return startsWith("wp-$routeId-")
}

fun RouteResponseDto.toSyncedRoute(
    userId: String,
    localRouteId: String = id,
    syncClientId: String? = null
): Route {
    val remoteUpdated = BackendTime.parseMillis(updatedAt)
    return Route(
        id = localRouteId,
        userId = userId,
        routeName = routeName,
        geometry = BackendGeometryMapper.decode(geometry),
        totalDistance = totalDistance ?: 0.0,
        routeType = routeType.toRouteType(),
        createdAt = BackendTime.parseMillis(createdAt),
        updatedAt = remoteUpdated,
        remoteId = id,
        remoteUpdatedAt = remoteUpdated,
        syncClientId = syncClientId
    )
}

fun WaypointResponseDto.toLocalWaypoint(localRouteId: String): Waypoint {
    return Waypoint(
        id = id,
        routeId = localRouteId,
        latitude = latitude,
        longitude = longitude,
        pointName = pointName,
        estimatedArrivalTime = BackendTime.parseMillis(estimatedArrivalTime),
        estimatedDepartureTime = estimatedDepartureTime?.let(BackendTime::parseMillis),
        orderIndex = orderIndex
    )
}
