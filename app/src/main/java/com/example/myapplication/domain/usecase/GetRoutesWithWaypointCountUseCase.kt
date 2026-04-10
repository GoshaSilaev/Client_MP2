package com.example.myapplication.domain.usecase

import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class GetRoutesWithWaypointCountUseCase(
    private val routesRepository: RoutesRepository,
    private val waypointsRepository: WaypointsRepository
) {
    suspend operator fun invoke(userId: String): List<RouteWithWaypointCount> {
        val routes = routesRepository.getRoutes(userId)
        return coroutineScope {
            routes.map { route ->
                async {
                    RouteWithWaypointCount(
                        route = route,
                        waypointCount = waypointsRepository.getWaypointCount(route.id)
                    )
                }
            }.map { deferred -> deferred.await() }
        }
    }
}
