package com.example.myapplication.data.routes

import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import kotlinx.coroutines.delay
import kotlin.random.Random

class FakeRoutesRepository : RoutesRepository {

    private val routesByUserId = mutableMapOf<String, MutableList<Route>>()

    override suspend fun getRoutes(userId: String): List<Route> {
        delay(800)
        ensureSeedData(userId)
        return routesByUserId[userId].orEmpty().sortedByDescending { it.updatedAt }
    }

    override suspend fun getRouteById(userId: String, routeId: String): Route? {
        delay(400)
        ensureSeedData(userId)
        return routesByUserId[userId]
            ?.firstOrNull { route -> route.id == routeId }
    }

    override suspend fun createRoute(userId: String, routeName: String): Route {
        delay(500)
        ensureSeedData(userId)

        val now = System.currentTimeMillis()
        val route = Route(
            id = "route-$now",
            userId = userId,
            routeName = routeName,
            geometry = emptyList(),
            totalDistance = Random.nextDouble(from = 4.5, until = 28.0),
            createdAt = now,
            updatedAt = now
        )

        routesByUserId.getOrPut(userId) { mutableListOf() }.add(route)
        return route
    }

    override suspend fun deleteRoute(userId: String, routeId: String) {
        delay(350)
        routesByUserId[userId]?.removeAll { it.id == routeId }
    }

    private fun ensureSeedData(userId: String) {
        if (routesByUserId.containsKey(userId)) return

        val now = System.currentTimeMillis()
        routesByUserId[userId] = mutableListOf(
            Route(
                id = "route-1",
                userId = userId,
                routeName = "Карельский трек",
                geometry = listOf(
                    GeoPoint(61.7865, 34.3469),
                    GeoPoint(61.7921, 34.4022),
                    GeoPoint(61.8110, 34.4558)
                ),
                totalDistance = 12.7,
                createdAt = now - 7_200_000,
                updatedAt = now - 1_800_000
            ),
            Route(
                id = "route-2",
                userId = userId,
                routeName = "Ладожский берег",
                geometry = listOf(
                    GeoPoint(61.0022, 30.1155),
                    GeoPoint(61.0140, 30.1751)
                ),
                totalDistance = 8.3,
                createdAt = now - 12_600_000,
                updatedAt = now - 5_400_000
            ),
            Route(
                id = "route-3",
                userId = userId,
                routeName = "Тестовый маршрут",
                geometry = emptyList(),
                totalDistance = 0.0,
                createdAt = now - 16_200_000,
                updatedAt = now - 10_800_000
            )
        )
    }

}
