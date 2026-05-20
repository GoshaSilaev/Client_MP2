package com.example.myapplication.feature.route.edit

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.Waypoint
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
class RouteEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `map add selects new geometry point and recalculates count`() = runTest {
        val viewModel = RouteEditViewModel(
            routeId = "route-1",
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = "route-1",
                    userId = "user-1",
                    routeName = "Тестовый маршрут",
                    geometry = listOf(GeoPoint(61.10, 30.10)),
                    totalDistance = 0.0,
                    routeType = RouteType.HIKING,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository()
        )

        advanceUntilIdle()
        viewModel.addGeometryPointFromMap(GeoPoint(61.20, 30.20))

        val state = viewModel.uiState.value
        assertEquals(2, state.geometryPointCount)
        assertEquals(1, state.selectedGeometryPointIndex)
        assertEquals("61.2", state.newPointLatitudeText)
        assertEquals("30.2", state.newPointLongitudeText)
        assertTrue(state.infoMessage!!.contains("карты"))
    }

    @Test
    fun `manual update rewrites selected geometry point`() = runTest {
        val viewModel = RouteEditViewModel(
            routeId = "route-1",
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                Route(
                    id = "route-1",
                    userId = "user-1",
                    routeName = "Тестовый маршрут",
                    geometry = listOf(
                        GeoPoint(61.10, 30.10),
                        GeoPoint(61.20, 30.20)
                    ),
                    totalDistance = 0.0,
                    routeType = RouteType.HIKING,
                    createdAt = 1L,
                    updatedAt = 2L
                )
            ),
            waypointsRepository = FakeWaypointsRepository()
        )

        advanceUntilIdle()
        viewModel.selectGeometryPoint(0)
        viewModel.onNewLatitudeChange("61.55")
        viewModel.onNewLongitudeChange("30.77")
        viewModel.updateSelectedGeometryPoint()

        val state = viewModel.uiState.value
        assertEquals(0, state.selectedGeometryPointIndex)
        assertEquals(61.55, state.geometryPoints.first().latitude, 0.0)
        assertEquals(30.77, state.geometryPoints.first().longitude, 0.0)
        assertTrue(state.infoMessage!!.contains("вручную"))
    }

    @Test
    fun `load marks route points that already have stops`() = runTest {
        val route = testRoute(
            geometry = listOf(
                GeoPoint(61.10, 30.10),
                GeoPoint(61.20, 30.20),
                GeoPoint(61.30, 30.30)
            )
        )
        val viewModel = RouteEditViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = FakeWaypointsRepository(
                listOf(
                    Waypoint(
                        id = "wp-1",
                        routeId = route.id,
                        latitude = 61.20,
                        longitude = 30.20,
                        pointName = "База",
                        estimatedArrivalTime = 1000L,
                        orderIndex = 0
                    )
                )
            )
        )

        advanceUntilIdle()

        assertEquals(setOf(1), viewModel.uiState.value.stopPointIndexes)
        assertEquals("База", viewModel.uiState.value.stopPointNames[1])
    }

    @Test
    fun `load focuses requested stop waypoint`() = runTest {
        val route = testRoute(
            geometry = listOf(
                GeoPoint(61.10, 30.10),
                GeoPoint(61.20, 30.20),
                GeoPoint(61.30, 30.30)
            )
        )
        val viewModel = RouteEditViewModel(
            routeId = route.id,
            focusWaypointId = "wp-1",
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = FakeWaypointsRepository(
                listOf(
                    Waypoint(
                        id = "wp-1",
                        routeId = route.id,
                        latitude = 61.20,
                        longitude = 30.20,
                        pointName = "База",
                        estimatedArrivalTime = 1000L,
                        orderIndex = 0
                    )
                )
            )
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.selectedGeometryPointIndex)
        assertEquals("61.2", state.newPointLatitudeText)
        assertEquals("30.2", state.newPointLongitudeText)
        assertTrue(state.infoMessage!!.contains("База"))
    }

    @Test
    fun `save keeps stop when route point coordinates change`() = runTest {
        val route = testRoute(
            geometry = listOf(
                GeoPoint(61.10, 30.10),
                GeoPoint(61.20, 30.20)
            )
        )
        val waypointsRepository = FakeWaypointsRepository(
            listOf(
                Waypoint(
                    id = "wp-1",
                    routeId = route.id,
                    latitude = 61.20,
                    longitude = 30.20,
                    pointName = "База",
                    estimatedArrivalTime = 1000L,
                    orderIndex = 0
                )
            )
        )
        val viewModel = RouteEditViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = waypointsRepository
        )

        advanceUntilIdle()
        viewModel.selectGeometryPoint(1)
        viewModel.onNewLatitudeChange("61.25")
        viewModel.onNewLongitudeChange("30.25")
        viewModel.updateSelectedGeometryPoint()
        viewModel.save()
        advanceUntilIdle()

        val savedStop = waypointsRepository.savedWaypoints(route.id).single()
        assertEquals(setOf(1), viewModel.uiState.value.stopPointIndexes)
        assertEquals(61.25, savedStop.latitude, 0.0)
        assertEquals(30.25, savedStop.longitude, 0.0)
        assertEquals("База", savedStop.pointName)
    }

    @Test
    fun `moving route point moves stop flag with that point`() = runTest {
        val route = testRoute(
            geometry = listOf(
                GeoPoint(61.10, 30.10),
                GeoPoint(61.20, 30.20),
                GeoPoint(61.30, 30.30)
            )
        )
        val waypointsRepository = FakeWaypointsRepository(
            listOf(
                Waypoint(
                    id = "wp-1",
                    routeId = route.id,
                    latitude = 61.20,
                    longitude = 30.20,
                    pointName = "База",
                    estimatedArrivalTime = 1000L,
                    orderIndex = 0
                )
            )
        )
        val viewModel = RouteEditViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = waypointsRepository
        )

        advanceUntilIdle()
        viewModel.moveGeometryPointDown(1)
        viewModel.save()
        advanceUntilIdle()

        val savedStop = waypointsRepository.savedWaypoints(route.id).single()
        assertEquals(setOf(2), viewModel.uiState.value.stopPointIndexes)
        assertEquals(61.20, savedStop.latitude, 0.0)
        assertEquals(30.20, savedStop.longitude, 0.0)
    }

    @Test
    fun `save stores stop departure time when range is entered`() = runTest {
        val route = testRoute(
            geometry = listOf(GeoPoint(61.10, 30.10))
        )
        val arrivalTime = 1_800_000_000_000L
        val waypointsRepository = FakeWaypointsRepository()
        val viewModel = RouteEditViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = waypointsRepository
        )

        advanceUntilIdle()
        viewModel.onStopPointToggle(index = 0, isStop = true)
        viewModel.onStopArrivalTimeSelected(index = 0, value = arrivalTime)
        viewModel.onStopDurationHoursChange(index = 0, value = "8")
        viewModel.save()
        advanceUntilIdle()

        val savedStop = waypointsRepository.savedWaypoints(route.id).single()
        assertEquals(arrivalTime, savedStop.estimatedArrivalTime)
        assertEquals(arrivalTime + 8 * 3_600_000L, savedStop.estimatedDepartureTime)
    }

    @Test
    fun `save stores edited stop point name`() = runTest {
        val route = testRoute(
            geometry = listOf(GeoPoint(61.10, 30.10))
        )
        val arrivalTime = 1_800_000_000_000L
        val waypointsRepository = FakeWaypointsRepository()
        val viewModel = RouteEditViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = waypointsRepository
        )

        advanceUntilIdle()
        viewModel.onStopPointToggle(index = 0, isStop = true)
        viewModel.onStopPointNameChange(index = 0, value = "Стоянка у мыса")
        viewModel.onStopArrivalTimeSelected(index = 0, value = arrivalTime)
        viewModel.save()
        advanceUntilIdle()

        val savedStop = waypointsRepository.savedWaypoints(route.id).single()
        assertEquals("Стоянка у мыса", savedStop.pointName)
    }

    @Test
    fun `save rejects stop duration without arrival date`() = runTest {
        val route = testRoute(
            geometry = listOf(GeoPoint(61.10, 30.10))
        )
        val waypointsRepository = FakeWaypointsRepository()
        val viewModel = RouteEditViewModel(
            routeId = route.id,
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(route),
            waypointsRepository = waypointsRepository
        )

        advanceUntilIdle()
        viewModel.onStopPointToggle(index = 0, isStop = true)
        viewModel.onStopDurationHoursChange(index = 0, value = "8")
        viewModel.save()
        advanceUntilIdle()

        assertTrue(waypointsRepository.savedWaypoints(route.id).isEmpty())
        assertEquals("Выбери дату", viewModel.uiState.value.stopArrivalTimeErrors[0])
    }

    @Test
    fun `load ignores invalid route geometry points`() = runTest {
        val viewModel = RouteEditViewModel(
            routeId = "route-1",
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                testRoute(
                    geometry = listOf(
                        GeoPoint(61.10, 30.10),
                        GeoPoint(Double.NaN, 30.20),
                        GeoPoint(95.0, 30.30)
                    )
                )
            ),
            waypointsRepository = FakeWaypointsRepository()
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(GeoPoint(61.10, 30.10)), state.geometryPoints)
        assertEquals(1, state.geometryPointCount)
    }

    @Test
    fun `map callbacks ignore invalid coordinates`() = runTest {
        val viewModel = RouteEditViewModel(
            routeId = "route-1",
            authRepository = FakeAuthRepository(UserProfile("user-1", "demo@route.app")),
            routesRepository = FakeRoutesRepository(
                testRoute(geometry = listOf(GeoPoint(61.10, 30.10)))
            ),
            waypointsRepository = FakeWaypointsRepository()
        )

        advanceUntilIdle()
        viewModel.addGeometryPointFromMap(GeoPoint(Double.POSITIVE_INFINITY, 30.20))
        viewModel.updateGeometryPointFromMap(0, GeoPoint(61.20, Double.NaN))

        val state = viewModel.uiState.value
        assertEquals(listOf(GeoPoint(61.10, 30.10)), state.geometryPoints)
        assertEquals(1, state.geometryPointCount)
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

    private fun testRoute(
        geometry: List<GeoPoint>
    ): Route {
        return Route(
            id = "route-1",
            userId = "user-1",
            routeName = "Тестовый маршрут",
            geometry = geometry,
            totalDistance = 0.0,
            routeType = RouteType.HIKING,
            createdAt = 1L,
            updatedAt = 2L
        )
    }

    private class FakeRoutesRepository(
        route: Route?
    ) : RoutesRepository {
        private var route: Route? = route

        override suspend fun getRoutes(userId: String): List<Route> = listOfNotNull(route)
        override suspend fun getRouteById(userId: String, routeId: String): Route? = route
        override suspend fun createRoute(userId: String, routeName: String, routeType: RouteType): Route {
            throw UnsupportedOperationException()
        }
        override suspend fun updateRoute(route: Route): Route {
            this.route = route
            return route
        }
        override suspend fun deleteRoute(userId: String, routeId: String) = Unit
    }

    private class FakeWaypointsRepository(
        initialWaypoints: List<Waypoint> = emptyList()
    ) : WaypointsRepository {
        private val waypointsByRouteId = initialWaypoints
            .groupBy { waypoint -> waypoint.routeId }
            .mapValues { (_, waypoints) -> waypoints.toMutableList() }
            .toMutableMap()

        fun savedWaypoints(routeId: String): List<Waypoint> {
            return waypointsByRouteId[routeId].orEmpty().sortedBy { waypoint -> waypoint.orderIndex }
        }

        override suspend fun getWaypoints(routeId: String): List<Waypoint> = savedWaypoints(routeId)

        override suspend fun getWaypointCount(routeId: String): Int = savedWaypoints(routeId).size

        override suspend fun getWaypointById(routeId: String, waypointId: String): Waypoint? {
            return savedWaypoints(routeId).firstOrNull { waypoint -> waypoint.id == waypointId }
        }

        override suspend fun createWaypoint(routeId: String, pointName: String?): Waypoint {
            throw UnsupportedOperationException()
        }

        override suspend fun upsertWaypoint(waypoint: Waypoint): Waypoint {
            val waypoints = waypointsByRouteId.getOrPut(waypoint.routeId) { mutableListOf() }
            val index = waypoints.indexOfFirst { saved -> saved.id == waypoint.id }
            if (index >= 0) {
                waypoints[index] = waypoint
            } else {
                waypoints += waypoint
            }
            return waypoint
        }

        override suspend fun updateWaypoint(waypoint: Waypoint): Waypoint = upsertWaypoint(waypoint)

        override suspend fun moveWaypoint(routeId: String, waypointId: String, newIndex: Int): Waypoint? {
            throw UnsupportedOperationException()
        }

        override suspend fun deleteWaypoint(routeId: String, waypointId: String) {
            waypointsByRouteId[routeId]?.removeAll { waypoint -> waypoint.id == waypointId }
        }
    }
}
