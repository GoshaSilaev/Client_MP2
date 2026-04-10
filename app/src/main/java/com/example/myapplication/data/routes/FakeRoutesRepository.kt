package com.example.myapplication.data.routes

import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import kotlinx.coroutines.delay
import kotlin.random.Random

class FakeRoutesRepository : RoutesRepository {

    private val routesByUserId = mutableMapOf<String, MutableList<Route>>()

    override suspend fun getRoutes(userId: String): List<Route> {
        delay(800)
        ensureSeedData(userId)
        return routesByUserId[userId]
            .orEmpty()
            .sortedByDescending { route -> route.updatedAt }
    }

    override suspend fun getRouteById(userId: String, routeId: String): Route? {
        delay(400)
        ensureSeedData(userId)
        return routesByUserId[userId]
            ?.firstOrNull { route -> route.id == routeId }
    }

    override suspend fun createRoute(
        userId: String,
        routeName: String,
        routeType: RouteType
    ): Route {
        delay(500)
        ensureSeedData(userId)

        val now = System.currentTimeMillis()
        val route = Route(
            id = "route-$now",
            userId = userId,
            routeName = routeName,
            geometry = emptyList(),
            totalDistance = Random.nextDouble(from = 4.5, until = 28.0),
            routeType = routeType,
            createdAt = now,
            updatedAt = now
        )

        routesByUserId.getOrPut(userId) { mutableListOf() }.add(route)
        return route
    }

    override suspend fun updateRoute(route: Route): Route {
        delay(450)
        val userId = route.userId
            ?: throw IllegalStateException("Route.userId обязателен для fake update")
        ensureSeedData(userId)

        val list = routesByUserId.getOrPut(userId) { mutableListOf() }
        val index = list.indexOfFirst { saved -> saved.id == route.id }
        if (index == -1) throw IllegalStateException("Маршрут не найден")

        val updated = route.copy(updatedAt = System.currentTimeMillis())
        list[index] = updated
        return updated
    }

    override suspend fun deleteRoute(userId: String, routeId: String) {
        delay(350)
        routesByUserId[userId]?.removeAll { route -> route.id == routeId }
    }

    private fun ensureSeedData(userId: String) {
        if (routesByUserId.containsKey(userId)) return
        routesByUserId[userId] = MockScenarioCatalog.seedRoutes(
            userId = userId,
            now = System.currentTimeMillis()
        )
    }
}
