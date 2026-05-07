package com.example.myapplication.data.local.seed

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.model.Route

class DemoSeedInitializer(
    private val routeDao: RouteDao,
    private val waypointDao: WaypointDao,
    private val settingsRepository: SettingsRepository
) {

    suspend fun ensureSeedForUser(userId: String) {
        val settings = settingsRepository.getSettings()
        if (!settings.demoDataEnabled) return

        val now = System.currentTimeMillis()
        val demoRoutes = MockScenarioCatalog.seedRoutes(userId = userId, now = now)
        demoRoutes.forEach { route -> ensureDemoRoute(userId, route) }

        demoRoutes.forEach { route ->
            val expectedWaypoints = MockScenarioCatalog
                .seedWaypoints(routeId = route.id, now = now)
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
}
