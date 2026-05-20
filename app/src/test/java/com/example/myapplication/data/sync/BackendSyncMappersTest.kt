package com.example.myapplication.data.sync

import com.example.myapplication.data.backup.RouteBackupRoute
import com.example.myapplication.data.backup.RouteBackupWaypoint
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.remote.BackendGeometryMapper
import com.example.myapplication.data.remote.dto.RouteResponseDto
import com.example.myapplication.data.remote.dto.WaypointResponseDto
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackendSyncMappersTest {

    @Test
    fun `sync upsert keeps local and remote route ids`() {
        val route = Route(
            id = "local-route-1",
            userId = "user-1",
            routeName = "Lake Route",
            geometry = listOf(GeoPoint(60.1, 30.2), GeoPoint(60.3, 30.4)),
            totalDistance = 12.5,
            routeType = RouteType.WATER,
            createdAt = 1_767_261_000_000L,
            updatedAt = 1_767_261_100_000L,
            remoteId = "server-route-1",
            remoteUpdatedAt = 1_767_261_600_000L
        )
        val backupRoute = RouteBackupRoute(
            route = route,
            waypoints = listOf(
                RouteBackupWaypoint(
                    waypoint = Waypoint(
                        id = "wp-2",
                        routeId = route.id,
                        latitude = 60.3,
                        longitude = 30.4,
                        pointName = "Finish",
                        estimatedArrivalTime = 1_767_272_400_000L,
                        orderIndex = 2
                    ),
                    forecasts = emptyList()
                ),
                RouteBackupWaypoint(
                    waypoint = Waypoint(
                        id = "wp-1",
                        routeId = route.id,
                        latitude = 60.1,
                        longitude = 30.2,
                        pointName = "Start",
                        estimatedArrivalTime = 1_767_261_600_000L,
                        estimatedDepartureTime = 1_767_290_400_000L,
                        orderIndex = 1
                    ),
                    forecasts = emptyList()
                )
            )
        )

        val request = backupRoute.toSyncUpsertRequestDto()

        assertEquals("local-route-1", request.clientRouteId)
        assertEquals("server-route-1", request.routeId)
        assertEquals("2026-01-01T10:00:00.000Z", request.baseUpdatedAt)
        assertEquals("Lake Route", request.routeName)
        assertEquals("WATER", request.routeType)
        assertEquals(route.geometry, BackendGeometryMapper.decode(request.geometry))
        assertEquals(12.5, request.totalDistance ?: 0.0, 0.0)
        assertEquals(listOf("wp-1", "wp-2"), request.waypoints.map { item -> item.id })
        assertEquals("2026-01-01T10:00:00.000Z", request.waypoints.first().estimatedArrivalTime)
        assertEquals("2026-01-01T18:00:00.000Z", request.waypoints.first().estimatedDepartureTime)
    }

    @Test
    fun `sync update omits generated local waypoint id`() {
        val route = Route(
            id = "local-route-1",
            userId = "user-1",
            routeName = "Lake Route",
            geometry = listOf(GeoPoint(60.1, 30.2), GeoPoint(60.3, 30.4)),
            totalDistance = 12.5,
            routeType = RouteType.WATER,
            createdAt = 1_767_261_000_000L,
            updatedAt = 1_767_261_100_000L,
            remoteId = "server-route-1",
            remoteUpdatedAt = 1_767_261_600_000L
        )
        val backupRoute = RouteBackupRoute(
            route = route,
            waypoints = listOf(
                RouteBackupWaypoint(
                    waypoint = Waypoint(
                        id = "server-wp-1",
                        routeId = route.id,
                        latitude = 60.1,
                        longitude = 30.2,
                        pointName = "Start",
                        estimatedArrivalTime = 1_767_261_600_000L,
                        orderIndex = 0
                    ),
                    forecasts = emptyList()
                ),
                RouteBackupWaypoint(
                    waypoint = Waypoint(
                        id = "wp-local-route-1-1-1767261600000",
                        routeId = route.id,
                        latitude = 60.3,
                        longitude = 30.4,
                        pointName = "New stop",
                        estimatedArrivalTime = 1_767_272_400_000L,
                        orderIndex = 1
                    ),
                    forecasts = emptyList()
                )
            )
        )

        val request = backupRoute.toSyncUpsertRequestDto()

        assertEquals("server-wp-1", request.waypoints[0].id)
        assertNull(request.waypoints[1].id)
    }

    @Test
    fun `route response stores backend id as remote id`() {
        val geometry = listOf(GeoPoint(61.0, 31.0), GeoPoint(61.2, 31.4))
        val response = RouteResponseDto(
            id = "server-route-2",
            routeName = "River Route",
            routeType = "WATER",
            geometry = BackendGeometryMapper.encode(geometry),
            totalDistance = 34.2,
            createdAt = "2026-01-01T08:00:00Z",
            updatedAt = "2026-01-01T10:00:00Z",
            waypoints = listOf(
                WaypointResponseDto(
                    id = "server-wp-1",
                    routeId = "server-route-2",
                    latitude = 61.0,
                    longitude = 31.0,
                    pointName = "Camp",
                    estimatedArrivalTime = "2026-01-01T12:00:00Z",
                    estimatedDepartureTime = "2026-01-01T18:00:00Z",
                    orderIndex = 1
                )
            )
        )

        val route = response.toSyncedRoute(
            userId = "user-1",
            localRouteId = "local-route-2"
        )
        val waypoint = response.waypoints.first().toLocalWaypoint(localRouteId = route.id)

        assertEquals("local-route-2", route.id)
        assertEquals("server-route-2", route.remoteId)
        assertEquals(1_767_261_600_000L, route.remoteUpdatedAt)
        assertEquals(RouteType.WATER, route.routeType)
        assertEquals(geometry, route.geometry)
        assertEquals("server-wp-1", waypoint.id)
        assertEquals("local-route-2", waypoint.routeId)
        assertEquals(1_767_268_800_000L, waypoint.estimatedArrivalTime)
        assertEquals(1_767_290_400_000L, waypoint.estimatedDepartureTime)
    }

    @Test
    fun `route deletion maps to backend delete request`() {
        val request = RouteDeletionEntity(
            clientRouteId = "local-route-3",
            userId = "user-1",
            remoteRouteId = "server-route-3",
            baseUpdatedAt = 1_767_261_600_000L,
            deletedAt = 1_767_261_700_000L
        ).toSyncDeleteRequestDto()

        assertEquals("local-route-3", request.clientRouteId)
        assertEquals("server-route-3", request.routeId)
        assertEquals("2026-01-01T10:00:00.000Z", request.baseUpdatedAt)
    }
}
