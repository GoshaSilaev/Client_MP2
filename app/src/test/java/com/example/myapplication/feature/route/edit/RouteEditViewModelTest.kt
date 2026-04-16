package com.example.myapplication.feature.route.edit

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.UserProfile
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
            )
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
            )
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
}
