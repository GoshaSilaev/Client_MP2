package com.example.myapplication.feature.waypoints.list

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WaypointsListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `select waypoint enables focused map mode`() = runTest {
        val viewModel = createViewModel()

        viewModel.loadWaypoints()
        advanceUntilIdle()
        viewModel.selectWaypoint("wp-2")

        val state = viewModel.uiState.value as WaypointsListUiState.Content
        assertEquals("wp-2", state.selectedWaypointId)
        assertTrue(state.isFocusedOnSelection)
    }

    @Test
    fun `show route overview clears focused map mode`() = runTest {
        val viewModel = createViewModel()

        viewModel.loadWaypoints()
        advanceUntilIdle()
        viewModel.selectWaypoint("wp-2")
        viewModel.showRouteOverview()

        val state = viewModel.uiState.value as WaypointsListUiState.Content
        assertEquals("wp-2", state.selectedWaypointId)
        assertFalse(state.isFocusedOnSelection)
    }

    private fun createViewModel(): WaypointsListViewModel {
        return WaypointsListViewModel(
            routeId = "route-1",
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(),
            waypointsRepository = FakeWaypointsRepository(),
            weatherRepository = FakeWeatherRepository()
        )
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

    private class FakeRoutesRepository : RoutesRepository {
        private val route = Route(
            id = "route-1",
            userId = "user-1",
            routeName = "Тестовый маршрут",
            geometry = listOf(
                GeoPoint(61.10, 30.10),
                GeoPoint(61.20, 30.20)
            ),
            totalDistance = 10.0,
            routeType = RouteType.HIKING,
            createdAt = 1L,
            updatedAt = 2L
        )

        override suspend fun getRoutes(userId: String): List<Route> = listOf(route)

        override suspend fun getRouteById(userId: String, routeId: String): Route? = route

        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route {
            throw UnsupportedOperationException()
        }

        override suspend fun updateRoute(route: Route): Route = route

        override suspend fun deleteRoute(userId: String, routeId: String) = Unit
    }

    private class FakeWaypointsRepository : WaypointsRepository {
        private val items = listOf(
            Waypoint(
                id = "wp-1",
                routeId = "route-1",
                latitude = 61.10,
                longitude = 30.10,
                pointName = "Старт",
                estimatedArrivalTime = 10L,
                orderIndex = 0
            ),
            Waypoint(
                id = "wp-2",
                routeId = "route-1",
                latitude = 61.20,
                longitude = 30.20,
                pointName = "Лагерь",
                estimatedArrivalTime = 20L,
                orderIndex = 1
            )
        )

        override suspend fun getWaypoints(routeId: String): List<Waypoint> = items

        override suspend fun getWaypointCount(routeId: String): Int = items.size

        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? {
            return items.firstOrNull { waypoint -> waypoint.id == waypointId }
        }

        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint {
            throw UnsupportedOperationException()
        }

        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint = waypoint

        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = waypoint

        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? {
            return items.firstOrNull { waypoint -> waypoint.id == waypointId }
        }

        override suspend fun deleteWaypoint(routeId: String, waypointId: String) = Unit
    }

    private class FakeWeatherRepository : WeatherRepository {
        override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> = emptyList()

        override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> = emptyList()

        override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? = null

        override suspend fun getForecastByWaypointId(waypointId: String) = null
    }
}
