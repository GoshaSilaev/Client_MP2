package com.example.myapplication.data.routes

import com.example.myapplication.data.local.db.dao.RouteDeletionDao
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.local.seed.DemoSeedInitializer
import com.example.myapplication.data.local.seed.DemoRoutes
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType

class RoomRoutesRepository(
    private val routeDao: RouteDao,
    private val routeDeletionDao: RouteDeletionDao,
    private val demoSeedInitializer: DemoSeedInitializer,
    private val settingsRepository: SettingsRepository
) : RoutesRepository {

    override suspend fun getRoutes(userId: String): List<Route> {
        demoSeedInitializer.ensureSeedForUser(userId)
        val routes = routeDao.getRoutesByUserId(userId).map { entity -> entity.toDomain() }
        return if (settingsRepository.getSettings().demoDataEnabled) {
            routes
        } else {
            routes.filterNot { route -> DemoRoutes.isDemoRouteId(route.id) }
        }
    }

    override suspend fun getRouteById(userId: String, routeId: String): Route? {
        demoSeedInitializer.ensureSeedForUser(userId)
        if (!settingsRepository.getSettings().demoDataEnabled && DemoRoutes.isDemoRouteId(routeId)) {
            return null
        }
        return routeDao.getRouteById(userId, routeId)?.toDomain()
    }

    override suspend fun createRoute(
        userId: String,
        routeName: String,
        routeType: RouteType
    ): Route {
        demoSeedInitializer.ensureSeedForUser(userId)
        val now = System.currentTimeMillis()
        val route = Route(
            id = "route-$now",
            userId = userId,
            routeName = routeName,
            routeType = routeType,
            createdAt = now,
            updatedAt = now
        )
        routeDao.upsert(route.toEntity())
        return route
    }

    override suspend fun updateRoute(route: Route): Route {
        val updated = route.copy(updatedAt = System.currentTimeMillis())
        routeDao.upsert(updated.toEntity())
        return updated
    }

    override suspend fun deleteRoute(userId: String, routeId: String) {
        val route = routeDao.getRouteById(userId, routeId)?.toDomain()
        val remoteId = route?.remoteId
        val remoteUpdatedAt = route?.remoteUpdatedAt
        if (remoteId != null && remoteUpdatedAt != null) {
            routeDeletionDao.upsert(
                RouteDeletionEntity(
                    clientRouteId = route.syncClientId ?: route.id,
                    userId = userId,
                    remoteRouteId = remoteId,
                    baseUpdatedAt = remoteUpdatedAt,
                    deletedAt = System.currentTimeMillis()
                )
            )
        }
        routeDao.deleteByUserIdAndRouteId(userId, routeId)
    }
}
