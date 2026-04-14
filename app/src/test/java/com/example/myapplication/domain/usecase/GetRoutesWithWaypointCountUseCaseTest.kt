package com.example.myapplication.domain.usecase

import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GetRoutesWithWaypointCountUseCaseTest {

    class FakeRoutesRepository(private val routes: List<Route>) : RoutesRepository {
        override suspend fun getRoutes(userId: String): List<Route> = routes
        override suspend fun getRouteById(userId: String, routeId: String): Route? = null
        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route =
            routes.first()

        override suspend fun updateRoute(route: Route): Route = route
        override suspend fun deleteRoute(userId: String, routeId: String) {}
    }

    class FakeWaypointsRepository(private val counts: Map<String, Int>) : WaypointsRepository {
        override suspend fun getWaypoints(routeId: String): List<Waypoint> = emptyList()
        override suspend fun getWaypointCount(routeId: String): Int = counts[routeId] ?: 0
        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? = null
        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint = throw NotImplementedError()
        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint = waypoint
        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = waypoint
        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? = null
        override suspend fun deleteWaypoint(routeId: String, waypointId: String) {}
    }

    @Test
    fun `invoke returns mapped list of routes with waypoint counts`() = runTest {
        // Arrange
        val userId = "user1"
        val route1 = Route("r1", userId, "Route 1", emptyList(), 10.0, RouteType.HIKING, 0L, 0L)
        val route2 = Route("r2", userId, "Route 2", emptyList(), 20.0, RouteType.WATER, 0L, 0L)

        val routesRepo = FakeRoutesRepository(listOf(route1, route2))
        val waypointsRepo = FakeWaypointsRepository(mapOf("r1" to 3, "r2" to 5))

        val useCase = GetRoutesWithWaypointCountUseCase(routesRepo, waypointsRepo)

        // Act
        val result = useCase(userId)

        // Assert
        assertEquals(2, result.size)
        assertEquals("r1", result[0].route.id)
        assertEquals(3, result[0].waypointCount)

        assertEquals("r2", result[1].route.id)
        assertEquals(5, result[1].waypointCount)
    }
}
