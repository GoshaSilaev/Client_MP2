package com.example.myapplication.data.routes

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.RouteDeletionDao
import com.example.myapplication.data.local.db.dao.WaypointCountByRouteId
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.local.db.entity.RouteEntity
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.seed.DemoSeedInitializer
import com.example.myapplication.data.settings.AppSettings
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.model.RouteType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomRoutesRepositoryTest {

    @Test
    fun `get routes hides demo routes when examples are disabled`() = runTest {
        val fixture = RoutesFixture(settings = AppSettings(demoDataEnabled = false))
        fixture.routeDao.routes["route-1"] = routeEntity(id = "route-1", routeName = "Карельский трек")
        fixture.routeDao.routes["local-route"] = routeEntity(id = "local-route", routeName = "User route")

        val routes = fixture.repository.getRoutes("user-1")
        val hiddenRoute = fixture.repository.getRouteById("user-1", "route-1")

        assertEquals(listOf("local-route"), routes.map { route -> route.id })
        assertNull(hiddenRoute)
        assertTrue(fixture.routeDao.routes.containsKey("route-1"))
    }

    @Test
    fun `get routes seeds and shows demo routes when examples are enabled`() = runTest {
        val fixture = RoutesFixture(settings = AppSettings(demoDataEnabled = true))
        fixture.routeDao.routes["local-route"] = routeEntity(id = "local-route", routeName = "User route")

        val routes = fixture.repository.getRoutes("user-1")

        assertTrue(routes.any { route -> route.id == "route-1" })
        assertTrue(routes.any { route -> route.id == "route-2" })
        assertTrue(routes.any { route -> route.id == "route-3" })
        assertTrue(routes.any { route -> route.id == "local-route" })
    }

    private class RoutesFixture(settings: AppSettings) {
        val routeDao = FakeRouteDao()
        val routeDeletionDao = FakeRouteDeletionDao()
        val waypointDao = FakeWaypointDao()
        val settingsRepository = FakeSettingsRepository(settings)
        val repository = RoomRoutesRepository(
            routeDao = routeDao,
            routeDeletionDao = routeDeletionDao,
            demoSeedInitializer = DemoSeedInitializer(
                routeDao = routeDao,
                waypointDao = waypointDao,
                settingsRepository = settingsRepository
            ),
            settingsRepository = settingsRepository
        )
    }

    private class FakeRouteDao : RouteDao {
        val routes = mutableMapOf<String, RouteEntity>()

        override suspend fun getRoutesByUserId(userId: String): List<RouteEntity> =
            routes.values.filter { route -> route.userId == userId }
                .sortedByDescending { route -> route.updatedAt }

        override suspend fun getRouteById(userId: String, routeId: String): RouteEntity? =
            routes[routeId]?.takeIf { route -> route.userId == userId }

        override suspend fun getRouteByRemoteId(userId: String, remoteId: String): RouteEntity? =
            routes.values.firstOrNull { route -> route.userId == userId && route.remoteId == remoteId }

        override suspend fun getRouteTypeById(routeId: String): String? = routes[routeId]?.routeType

        override suspend fun getRouteCountByUserId(userId: String): Int =
            routes.values.count { route -> route.userId == userId }

        override suspend fun upsert(route: RouteEntity) {
            routes[route.id] = route
        }

        override suspend fun upsertAll(routes: List<RouteEntity>) {
            routes.forEach { route -> upsert(route) }
        }

        override suspend fun touchRoute(routeId: String, updatedAt: Long) {
            routes[routeId] = routes[routeId]?.copy(updatedAt = updatedAt) ?: return
        }

        override suspend fun deleteByUserIdAndRouteId(userId: String, routeId: String) {
            if (routes[routeId]?.userId == userId) routes.remove(routeId)
        }
    }

    private class FakeRouteDeletionDao : RouteDeletionDao {
        val deletions = mutableMapOf<String, RouteDeletionEntity>()

        override suspend fun getByUserId(userId: String): List<RouteDeletionEntity> =
            deletions.values.filter { deletion -> deletion.userId == userId }

        override suspend fun upsert(deletion: RouteDeletionEntity) {
            deletions[deletion.clientRouteId] = deletion
        }

        override suspend fun deleteByUserIdAndClientRouteId(userId: String, clientRouteId: String) {
            if (deletions[clientRouteId]?.userId == userId) deletions.remove(clientRouteId)
        }

        override suspend fun deleteByUserIdAndRemoteRouteId(userId: String, remoteRouteId: String) {
            deletions.values.removeAll { deletion ->
                deletion.userId == userId && deletion.remoteRouteId == remoteRouteId
            }
        }
    }

    private class FakeWaypointDao : WaypointDao {
        val waypoints = mutableMapOf<String, WaypointEntity>()

        override suspend fun getWaypointsByRouteId(routeId: String): List<WaypointEntity> =
            waypoints.values.filter { waypoint -> waypoint.routeId == routeId }
                .sortedBy { waypoint -> waypoint.orderIndex }

        override suspend fun getWaypointCountByRouteId(routeId: String): Int =
            waypoints.values.count { waypoint -> waypoint.routeId == routeId }

        override suspend fun getWaypointCountsByRouteIds(routeIds: List<String>): List<WaypointCountByRouteId> =
            routeIds.map { routeId ->
                WaypointCountByRouteId(
                    routeId = routeId,
                    count = waypoints.values.count { waypoint -> waypoint.routeId == routeId }
                )
            }

        override suspend fun getWaypointByRouteIdAndId(
            routeId: String,
            waypointId: String
        ): WaypointEntity? = waypoints[waypointId]?.takeIf { waypoint -> waypoint.routeId == routeId }

        override suspend fun getWaypointById(waypointId: String): WaypointEntity? = waypoints[waypointId]

        override suspend fun getWaypointIdsByRouteId(routeId: String): List<String> =
            getWaypointsByRouteId(routeId).map { waypoint -> waypoint.id }

        override suspend fun upsert(waypoint: WaypointEntity) {
            waypoints[waypoint.id] = waypoint
        }

        override suspend fun upsertAll(waypoints: List<WaypointEntity>) {
            waypoints.forEach { waypoint -> upsert(waypoint) }
        }

        override suspend fun deleteByRouteIdAndWaypointId(routeId: String, waypointId: String) {
            if (waypoints[waypointId]?.routeId == routeId) waypoints.remove(waypointId)
        }
    }

    private class FakeSettingsRepository(settings: AppSettings) : SettingsRepository {
        private val state = MutableStateFlow(settings)
        override val settingsFlow: Flow<AppSettings> = state
        override suspend fun getSettings(): AppSettings = state.value
        override suspend fun markAppLaunched() {
            state.value = state.value.copy(isFirstLaunch = false)
        }

        override suspend fun setDemoDataEnabled(enabled: Boolean) {
            state.value = state.value.copy(demoDataEnabled = enabled)
        }
    }

    private fun routeEntity(id: String, routeName: String): RouteEntity {
        return RouteEntity(
            id = id,
            userId = "user-1",
            routeName = routeName,
            geometry = emptyList(),
            totalDistance = 1.0,
            routeType = RouteType.HIKING.name,
            createdAt = 1000L,
            updatedAt = 1000L
        )
    }
}
