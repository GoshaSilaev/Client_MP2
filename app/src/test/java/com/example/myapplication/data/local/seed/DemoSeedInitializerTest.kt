package com.example.myapplication.data.local.seed

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointCountByRouteId
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.entity.RouteEntity
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.settings.AppSettings
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.model.RouteType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoSeedInitializerTest {

    @Test
    fun `seed keeps custom waypoint on example route`() = runTest {
        val fixture = SeedFixture()
        fixture.routeDao.routes["route-1"] = testRoute("route-1")
        fixture.waypointDao.waypoints["wp-route-1-start"] = testWaypoint(
            id = "wp-route-1-start",
            routeId = "route-1",
            orderIndex = 0
        )
        fixture.waypointDao.waypoints["wp-route-1-custom"] = testWaypoint(
            id = "wp-route-1-custom",
            routeId = "route-1",
            pointName = "Моя точка",
            orderIndex = 1
        )

        fixture.seed.ensureSeedForUser("user-1")

        assertTrue(fixture.waypointDao.waypoints.containsKey("wp-route-1-custom"))
        assertTrue(fixture.waypointDao.deletedWaypoints.isEmpty())
        assertTrue(fixture.waypointDao.waypoints.containsKey("wp-route-1-viewpoint"))
        assertTrue(fixture.waypointDao.waypoints.containsKey("wp-route-1-camp"))
    }

    @Test
    fun `seed repairs demo departure without overwriting waypoint details`() = runTest {
        val fixture = SeedFixture()
        fixture.routeDao.routes["route-1"] = testRoute("route-1")
        fixture.waypointDao.waypoints["wp-route-1-camp"] = testWaypoint(
            id = "wp-route-1-camp",
            routeId = "route-1",
            pointName = "Мой лагерь",
            estimatedDepartureTime = null,
            orderIndex = 2
        )

        fixture.seed.ensureSeedForUser("user-1")

        val camp = fixture.waypointDao.waypoints.getValue("wp-route-1-camp")
        assertEquals("Мой лагерь", camp.pointName)
        assertNotNull(camp.estimatedDepartureTime)
        assertTrue(fixture.waypointDao.deletedWaypoints.isEmpty())
    }

    private class SeedFixture {
        val routeDao = FakeRouteDao()
        val waypointDao = FakeWaypointDao()
        val settingsRepository = FakeSettingsRepository(AppSettings(demoDataEnabled = true))
        val seed = DemoSeedInitializer(
            routeDao = routeDao,
            waypointDao = waypointDao,
            settingsRepository = settingsRepository
        )
    }

    private class FakeRouteDao : RouteDao {
        val routes = mutableMapOf<String, RouteEntity>()

        override suspend fun getRoutesByUserId(userId: String): List<RouteEntity> =
            routes.values.filter { route -> route.userId == userId }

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

    private class FakeWaypointDao : WaypointDao {
        val waypoints = mutableMapOf<String, WaypointEntity>()
        val deletedWaypoints = mutableListOf<String>()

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
            if (waypoints[waypointId]?.routeId == routeId) {
                waypoints.remove(waypointId)
                deletedWaypoints += waypointId
            }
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

    private fun testRoute(id: String): RouteEntity {
        return RouteEntity(
            id = id,
            userId = "user-1",
            routeName = "Карельский трек",
            geometry = emptyList(),
            totalDistance = 12.7,
            routeType = RouteType.HIKING.name,
            createdAt = 1000L,
            updatedAt = 1000L
        )
    }

    private fun testWaypoint(
        id: String,
        routeId: String,
        pointName: String = "Точка",
        estimatedDepartureTime: Long? = 2000L,
        orderIndex: Int
    ): WaypointEntity {
        return WaypointEntity(
            id = id,
            routeId = routeId,
            latitude = 61.0,
            longitude = 34.0,
            pointName = pointName,
            estimatedArrivalTime = 1000L,
            estimatedDepartureTime = estimatedDepartureTime,
            orderIndex = orderIndex
        )
    }
}
