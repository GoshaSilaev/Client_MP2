package com.example.myapplication.data.routes

import com.example.myapplication.data.local.db.dao.RouteDeletionDao
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.local.seed.DemoSeedInitializer
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import kotlinx.coroutines.delay

class RoomRoutesRepository(
    private val routeDao: RouteDao,
    private val routeDeletionDao: RouteDeletionDao,
    private val demoSeedInitializer: DemoSeedInitializer
) : RoutesRepository {

    override suspend fun getRoutes(userId: String): List<Route> {
        delay(450)
        demoSeedInitializer.ensureSeedForUser(userId)
        return routeDao.getRoutesByUserId(userId).map { entity -> entity.toDomain() }
    }

    override suspend fun getRouteById(userId: String, routeId: String): Route? {
        delay(240)
        demoSeedInitializer.ensureSeedForUser(userId)
        return routeDao.getRouteById(userId, routeId)?.toDomain()
    }

    override suspend fun createRoute(
        userId: String,
        routeName: String,
        routeType: RouteType
    ): Route {
        delay(320)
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
        delay(320)
        val updated = route.copy(updatedAt = System.currentTimeMillis())
        routeDao.upsert(updated.toEntity())
        return updated
    }

    override suspend fun deleteRoute(userId: String, routeId: String) {
        delay(220)
        val route = routeDao.getRouteById(userId, routeId)?.toDomain()
        val remoteId = route?.remoteId
        val remoteUpdatedAt = route?.remoteUpdatedAt
        if (remoteId != null && remoteUpdatedAt != null) {
            routeDeletionDao.upsert(
                RouteDeletionEntity(
                    clientRouteId = route.id,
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
