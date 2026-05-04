package com.example.myapplication.data.local.seed

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.data.settings.SettingsRepository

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
        val missingRoutes = demoRoutes
            .filter { route -> routeDao.getRouteById(userId, route.id) == null }
            .map { route -> route.toEntity() }
        if (missingRoutes.isNotEmpty()) {
            routeDao.upsertAll(missingRoutes)
        }

        val waypointEntities = demoRoutes
            .filter { route -> waypointDao.getWaypointCountByRouteId(route.id) == 0 }
            .flatMap { route ->
                MockScenarioCatalog.seedWaypoints(routeId = route.id, now = now)
                    .map { waypoint -> waypoint.toEntity() }
            }
        if (waypointEntities.isNotEmpty()) {
            waypointDao.upsertAll(waypointEntities)
        }
    }
}
