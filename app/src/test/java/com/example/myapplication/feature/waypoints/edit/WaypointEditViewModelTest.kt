package com.example.myapplication.feature.waypoints.edit

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.Waypoint
import com.example.myapplication.navigation.AppDestinations
import com.example.myapplication.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WaypointEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `create mode seeds coordinates from route geometry`() = runTest {
        val viewModel = WaypointEditViewModel(
            routeId = "route-1",
            waypointId = AppDestinations.NEW_WAYPOINT_ID,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = "route-1",
                    userId = "user-1",
                    routeName = "Маршрут",
                    geometry = listOf(
                        GeoPoint(61.33, 30.44),
                        GeoPoint(61.55, 30.66)
                    ),
                    totalDistance = 0.0,
                    routeType = RouteType.HIKING,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository(),
            nowProvider = { 1_700_000_000_000L }
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isCreateMode)
        assertEquals("61.33", state.latitudeText)
        assertEquals("30.44", state.longitudeText)
        assertEquals(2, state.routeGeometry.size)
        assertTrue(state.referencePoints.isEmpty())
        assertTrue(state.infoMessage!!.contains("Остановка"))
        assertTrue(state.etaForecastHint!!.contains("доступное окно"))
    }

    @Test
    fun `edit mode loads route context without current point in references`() = runTest {
        val currentWaypoint = Waypoint(
            id = "wp-1",
            routeId = "route-1",
            latitude = 61.10,
            longitude = 30.10,
            pointName = "Пирс",
            estimatedArrivalTime = null,
            orderIndex = 0
        )
        val otherWaypoint = Waypoint(
            id = "wp-2",
            routeId = "route-1",
            latitude = 61.20,
            longitude = 30.20,
            pointName = "Лагерь",
            estimatedArrivalTime = null,
            orderIndex = 1
        )
        val viewModel = WaypointEditViewModel(
            routeId = "route-1",
            waypointId = currentWaypoint.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = "route-1",
                    userId = "user-1",
                    routeName = "Маршрут",
                    geometry = listOf(
                        GeoPoint(61.00, 30.00),
                        GeoPoint(61.50, 30.50)
                    ),
                    totalDistance = 0.0,
                    routeType = RouteType.HIKING,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository(
                existing = listOf(currentWaypoint, otherWaypoint)
            ),
            nowProvider = { 1_700_000_000_000L }
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(!state.isCreateMode)
        assertEquals(2, state.routeGeometry.size)
        assertEquals(1, state.referencePoints.size)
        assertEquals(61.20, state.referencePoints.first().latitude, 0.0)
        assertEquals(30.20, state.referencePoints.first().longitude, 0.0)
        assertTrue(state.etaForecastHint!!.contains("ближайшее доступное окно"))
    }

    @Test
    fun `map pick rewrites latitude and longitude text`() = runTest {
        val viewModel = WaypointEditViewModel(
            routeId = "route-1",
            waypointId = "wp-1",
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(null),
            waypointsRepository = FakeWaypointsRepository(
                existing = listOf(
                    Waypoint(
                        id = "wp-1",
                        routeId = "route-1",
                        latitude = 61.10,
                        longitude = 30.10,
                        pointName = "Пирс",
                        estimatedArrivalTime = null,
                        orderIndex = 0
                        )
                )
            ),
            nowProvider = { 1_700_000_000_000L }
        )

        advanceUntilIdle()
        viewModel.onMapPointPicked(GeoPoint(62.01, 31.02))

        val state = viewModel.uiState.value
        assertEquals("62.01", state.latitudeText)
        assertEquals("31.02", state.longitudeText)
        assertTrue(state.infoMessage!!.contains("карте"))
    }

    @Test
    fun `map pick snaps stop to nearest route point`() = runTest {
        val viewModel = WaypointEditViewModel(
            routeId = "route-1",
            waypointId = AppDestinations.NEW_WAYPOINT_ID,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = "route-1",
                    userId = "user-1",
                    routeName = "Маршрут",
                    geometry = listOf(
                        GeoPoint(61.00, 30.00),
                        GeoPoint(62.00, 31.00)
                    ),
                    totalDistance = 0.0,
                    routeType = RouteType.HIKING,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository(),
            nowProvider = { 1_700_000_000_000L }
        )

        advanceUntilIdle()
        viewModel.onMapPointPicked(GeoPoint(61.92, 30.95))

        val state = viewModel.uiState.value
        assertEquals("62.0", state.latitudeText)
        assertEquals("31.0", state.longitudeText)
        assertTrue(state.infoMessage!!.contains("опорной"))
    }

    @Test
    fun `eta change shows horizon warning when value too far`() = runTest {
        val viewModel = WaypointEditViewModel(
            routeId = "route-1",
            waypointId = AppDestinations.NEW_WAYPOINT_ID,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(null),
            waypointsRepository = FakeWaypointsRepository(),
            nowProvider = { 1_700_000_000_000L }
        )

        advanceUntilIdle()
        viewModel.onEstimatedArrivalChange("20.11.2023 00:00")

        val state = viewModel.uiState.value
        assertTrue(state.etaForecastHint!!.contains("72 часов"))
    }

    private class FakeAuthRepository(
        currentUser: UserProfile?
    ) : AuthRepository {
        private val current = MutableStateFlow(currentUser)
        override val currentUser: StateFlow<UserProfile?> = current

        override suspend fun hasActiveSession(): Boolean = current.value != null
        override suspend fun continueAsGuest(): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun login(email: String, password: String): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun register(email: String, password: String): Result<UserProfile> = Result.failure(UnsupportedOperationException())
        override suspend fun updateCurrentUserProfile(user: UserProfile) {
            current.value = user
        }
        override suspend fun logout() {
            current.value = null
        }
    }

    private class FakeRoutesRepository(
        private val route: Route?
    ) : RoutesRepository {
        override suspend fun getRoutes(userId: String): List<Route> = listOfNotNull(route)
        override suspend fun getRouteById(userId: String, routeId: String): Route? = route
        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route {
            throw UnsupportedOperationException()
        }
        override suspend fun updateRoute(route: Route): Route = route
        override suspend fun deleteRoute(userId: String, routeId: String) = Unit
    }

    private class FakeWaypointsRepository(
        private val existing: List<Waypoint> = emptyList()
    ) : WaypointsRepository {
        override suspend fun getWaypoints(routeId: String): List<Waypoint> = existing.filter { it.routeId == routeId }
        override suspend fun getWaypointCount(routeId: String): Int = getWaypoints(routeId).size
        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? {
            return existing.firstOrNull { it.routeId == routeId && it.id == waypointId }
        }
        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint = throw UnsupportedOperationException()
        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint = waypoint
        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = waypoint
        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? = null
        override suspend fun deleteWaypoint(routeId: String, waypointId: String) = Unit
    }
}
