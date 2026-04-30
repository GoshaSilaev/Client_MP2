package com.example.myapplication.domain.usecase

import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository

class GetRoutesWithWaypointCountUseCase(
    private val routesRepository: RoutesRepository,
    private val waypointsRepository: WaypointsRepository
) {
    suspend operator fun invoke(userId: String): List<RouteWithWaypointCount> {
        val routes = routesRepository.getRoutes(userId)
        val countsByRouteId = waypointsRepository.getWaypointCounts(
            routes.map { route -> route.id }
        )
        return routes.map { route ->
            RouteWithWaypointCount(
                route = route,
                waypointCount = countsByRouteId[route.id] ?: 0
            )
        }
    }
}
