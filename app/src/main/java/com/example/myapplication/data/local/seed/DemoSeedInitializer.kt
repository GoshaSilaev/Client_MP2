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

        val routeCount = routeDao.getRouteCountByUserId(userId)
        if (routeCount > 0) return

        val now = System.currentTimeMillis()
        val routeEntities = MockScenarioCatalog.seedRoutes(userId = userId, now = now)
            .map { route -> route.toEntity() }
        routeDao.upsertAll(routeEntities)

        val waypointEntities = routeEntities
            .flatMap { routeEntity ->
                MockScenarioCatalog.seedWaypoints(routeId = routeEntity.id, now = now)
                    .map { waypoint -> waypoint.toEntity() }
            }
        if (waypointEntities.isNotEmpty()) {
            waypointDao.upsertAll(waypointEntities)
        }
    }
}
