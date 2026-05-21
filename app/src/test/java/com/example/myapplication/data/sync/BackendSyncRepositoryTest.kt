package com.example.myapplication.data.sync

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.backup.RouteBackupRoute
import com.example.myapplication.data.backup.RouteBackupSnapshot
import com.example.myapplication.data.backup.RouteSnapshotStore
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.RouteDeletionDao
import com.example.myapplication.data.local.db.dao.WaypointCountByRouteId
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.local.db.entity.RouteEntity
import com.example.myapplication.data.local.db.entity.WaypointEntity
import com.example.myapplication.data.local.db.entity.WeatherForecastEntity
import com.example.myapplication.data.remote.api.SyncApi
import com.example.myapplication.data.remote.dto.DeletedRouteResponseDto
import com.example.myapplication.data.remote.dto.RouteResponseDto
import com.example.myapplication.data.remote.dto.SyncDeleteRoutesResponseDto
import com.example.myapplication.data.remote.dto.SyncPushRoutesResponseDto
import com.example.myapplication.data.remote.dto.SyncRouteDeleteRequestDto
import com.example.myapplication.data.remote.dto.SyncRouteDeleteResultResponseDto
import com.example.myapplication.data.remote.dto.SyncRoutePushResultResponseDto
import com.example.myapplication.data.remote.dto.SyncRouteUpsertRequestDto
import com.example.myapplication.data.remote.dto.SyncRoutesResponseDto
import com.example.myapplication.data.remote.dto.WaypointResponseDto
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendSyncRepositoryTest {

    @Test
    fun `guest preview does not call backend`() = runTest {
        val fixture = SyncFixture(user = GuestSession.profile())
        fixture.insertLocalRoute(id = "guest-route", userId = GuestSession.USER_ID)

        val preview = fixture.repository.getSyncPreview().getOrThrow()

        assertEquals(SyncAction.NO_CHANGES, preview.suggestedAction)
        assertNull(preview.remoteSummary)
        assertEquals(0, fixture.syncApi.getRoutesCalls)
    }

    @Test
    fun `sync uploads local routes and keeps local route id after backend assigns remote id`() = runTest {
        val fixture = SyncFixture()
        fixture.insertLocalRoute(id = "local-route", updatedAt = millis10)
        fixture.insertLocalWaypoint(routeId = "local-route", id = "local-wp")
        fixture.syncApi.getRoutesResponses += emptyRemote(serverTime = instant20)
        fixture.syncApi.pushRoutesResponse = SyncPushRoutesResponseDto(
            serverTime = instant20,
            results = listOf(
                SyncRoutePushResultResponseDto(
                    clientRouteId = "local-route",
                    status = "APPLIED",
                    route = remoteRoute(
                        id = "remote-route",
                        updatedAt = instant20,
                        waypointId = "remote-wp"
                    )
                )
            )
        )
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant20,
            routes = listOf(
                remoteRoute(
                    id = "remote-route",
                    updatedAt = instant20,
                    waypointId = "remote-wp"
                )
            ),
            deletedRoutes = emptyList(),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )

        val result = fixture.repository.syncAll().getOrThrow()

        assertEquals(SyncAction.UPLOAD, result.action)
        assertEquals("local-route", fixture.syncApi.pushedRoutes.single().clientRouteId)
        assertNull(fixture.syncApi.pushedRoutes.single().routeId)
        assertEquals("remote-route", fixture.routeDao.routes.getValue("local-route").remoteId)
        assertEquals("local-route", fixture.waypointDao.waypoints.getValue("remote-wp").routeId)
        assertEquals(millis20, fixture.authRepository.currentUser.value!!.lastSyncTimestamp)
        assertEquals(millis20, fixture.userProfilesRepository.profiles.getValue("user-1").lastSyncTimestamp)
    }

    @Test
    fun `sync upload moves local forecasts when backend assigns new waypoint id`() = runTest {
        val fixture = SyncFixture()
        fixture.insertLocalRoute(
            id = "local-route",
            remoteId = "remote-route",
            updatedAt = millis20,
            remoteUpdatedAt = millis10
        )
        fixture.insertLocalWaypoint(
            routeId = "local-route",
            id = "wp-local-route-0-1767261600000"
        )
        fixture.insertLocalForecast(
            id = "forecast-local",
            waypointId = "wp-local-route-0-1767261600000"
        )
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant10,
            routes = listOf(
                remoteRoute(
                    id = "remote-route",
                    updatedAt = instant10,
                    waypointId = "remote-old-wp"
                )
            ),
            deletedRoutes = emptyList(),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )
        fixture.syncApi.pushRoutesResponse = SyncPushRoutesResponseDto(
            serverTime = instant20,
            results = listOf(
                SyncRoutePushResultResponseDto(
                    clientRouteId = "local-route",
                    status = "APPLIED",
                    route = remoteRoute(
                        id = "remote-route",
                        updatedAt = instant20,
                        waypointId = "remote-new-wp",
                        routeName = "Local route"
                    )
                )
            )
        )
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant20,
            routes = listOf(
                remoteRoute(
                    id = "remote-route",
                    updatedAt = instant20,
                    waypointId = "remote-new-wp",
                    routeName = "Local route"
                )
            ),
            deletedRoutes = emptyList(),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )

        val result = fixture.repository.syncAll().getOrThrow()

        assertEquals(SyncAction.UPLOAD, result.action)
        assertFalse(fixture.waypointDao.waypoints.containsKey("wp-local-route-0-1767261600000"))
        assertEquals("local-route", fixture.waypointDao.waypoints.getValue("remote-new-wp").routeId)
        assertTrue(fixture.weatherForecastDao.getByWaypointId("wp-local-route-0-1767261600000").isEmpty())
        assertEquals(
            "forecast-local",
            fixture.weatherForecastDao.getByWaypointId("remote-new-wp").single().id
        )
    }

    @Test
    fun `sync downloads newer backend route and removes stale local waypoint`() = runTest {
        val fixture = SyncFixture()
        fixture.insertLocalRoute(
            id = "local-route",
            remoteId = "remote-route",
            updatedAt = millis10,
            remoteUpdatedAt = millis10,
            syncClientId = "route-sync-local-route"
        )
        fixture.insertLocalWaypoint(routeId = "local-route", id = "stale-wp")
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant20,
            routes = listOf(
                remoteRoute(
                    id = "remote-route",
                    updatedAt = instant20,
                    waypointId = "remote-wp"
                )
            ),
            deletedRoutes = emptyList(),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )

        val result = fixture.repository.syncAll().getOrThrow()

        assertEquals(SyncAction.DOWNLOAD, result.action)
        assertTrue(fixture.syncApi.pushedRoutes.isEmpty())
        assertFalse(fixture.waypointDao.waypoints.containsKey("stale-wp"))
        assertEquals("local-route", fixture.waypointDao.waypoints.getValue("remote-wp").routeId)
        assertEquals(millis20, fixture.routeDao.routes.getValue("local-route").remoteUpdatedAt)
    }

    @Test
    fun `sync keeps delete tombstone when backend reports delete conflict`() = runTest {
        val fixture = SyncFixture()
        fixture.routeDeletionDao.deletions["local-route"] = RouteDeletionEntity(
            clientRouteId = "local-route",
            userId = "user-1",
            remoteRouteId = "remote-route",
            baseUpdatedAt = millis10,
            deletedAt = millis20
        )
        fixture.syncApi.getRoutesResponses += emptyRemote(serverTime = instant20)
        fixture.syncApi.deleteRoutesResponse = SyncDeleteRoutesResponseDto(
            serverTime = instant20,
            results = listOf(
                SyncRouteDeleteResultResponseDto(
                    clientRouteId = "local-route",
                    status = "CONFLICT",
                    conflictCode = "SERVER_ROUTE_NEWER"
                )
            )
        )

        val result = fixture.repository.syncAll()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("более новая версия"))
        assertTrue(fixture.routeDeletionDao.deletions.containsKey("local-route"))
    }

    @Test
    fun `sync ignores delete tombstone when route was restored locally`() = runTest {
        val fixture = SyncFixture()
        fixture.insertLocalRoute(
            id = "local-route",
            remoteId = "remote-route",
            updatedAt = millis20,
            remoteUpdatedAt = millis10
        )
        fixture.insertLocalWaypoint(routeId = "local-route", id = "local-wp")
        fixture.routeDeletionDao.deletions["local-route"] = RouteDeletionEntity(
            clientRouteId = "local-route",
            userId = "user-1",
            remoteRouteId = "remote-route",
            baseUpdatedAt = millis10,
            deletedAt = millis20
        )
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant10,
            routes = listOf(
                remoteRoute(
                    id = "remote-route",
                    updatedAt = instant10,
                    waypointId = "remote-wp"
                )
            ),
            deletedRoutes = emptyList(),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )
        fixture.syncApi.pushRoutesResponse = SyncPushRoutesResponseDto(
            serverTime = instant20,
            results = listOf(
                SyncRoutePushResultResponseDto(
                    clientRouteId = "local-route",
                    status = "APPLIED",
                    route = remoteRoute(
                        id = "remote-route",
                        updatedAt = instant20,
                        waypointId = "remote-wp",
                        routeName = "Restored route"
                    )
                )
            )
        )
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant20,
            routes = listOf(
                remoteRoute(
                    id = "remote-route",
                    updatedAt = instant20,
                    waypointId = "remote-wp",
                    routeName = "Restored route"
                )
            ),
            deletedRoutes = emptyList(),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )

        val result = fixture.repository.syncAll().getOrThrow()

        assertEquals(SyncAction.UPLOAD, result.action)
        assertTrue(fixture.syncApi.deletedRoutes.isEmpty())
        assertEquals(listOf("local-route"), fixture.syncApi.pushedRoutes.map { route -> route.clientRouteId })
        assertFalse(fixture.routeDeletionDao.deletions.containsKey("local-route"))
    }

    @Test
    fun `sync recreates restored route when previous backend route was deleted`() = runTest {
        val fixture = SyncFixture()
        fixture.insertLocalRoute(
            id = "local-route",
            remoteId = "remote-old",
            updatedAt = millis20,
            remoteUpdatedAt = millis10
        )
        fixture.insertLocalWaypoint(routeId = "local-route", id = "local-wp")
        fixture.syncApi.getRoutesResponses += emptyRemote(serverTime = instant10)
        var pushCall = 0
        fixture.syncApi.pushRoutesHandler = { request ->
            pushCall += 1
            val pushedRoute = request.single()
            if (pushCall == 1) {
                assertEquals("local-route", pushedRoute.clientRouteId)
                assertEquals("remote-old", pushedRoute.routeId)
                SyncPushRoutesResponseDto(
                    serverTime = instant20,
                    results = listOf(
                        SyncRoutePushResultResponseDto(
                            clientRouteId = pushedRoute.clientRouteId,
                            status = "CONFLICT",
                            conflictCode = "DELETED_ON_SERVER"
                        )
                    )
                )
            } else {
                assertNotEquals("local-route", pushedRoute.clientRouteId)
                assertNull(pushedRoute.routeId)
                assertNull(pushedRoute.baseUpdatedAt)
                SyncPushRoutesResponseDto(
                    serverTime = instant20,
                    results = listOf(
                        SyncRoutePushResultResponseDto(
                            clientRouteId = pushedRoute.clientRouteId,
                            status = "APPLIED",
                            route = remoteRoute(
                                id = "remote-new",
                                updatedAt = instant20,
                                waypointId = "remote-wp",
                                routeName = "Restored route"
                            )
                        )
                    )
                )
            }
        }
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant20,
            routes = listOf(
                remoteRoute(
                    id = "remote-new",
                    updatedAt = instant20,
                    waypointId = "remote-wp",
                    routeName = "Restored route"
                )
            ),
            deletedRoutes = listOf(
                DeletedRouteResponseDto(
                    routeId = "remote-old",
                    deletedAt = instant20
                )
            ),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )

        val result = fixture.repository.syncAll().getOrThrow()

        val restoredRoute = fixture.routeDao.routes.getValue("local-route")
        assertEquals(SyncAction.UPLOAD, result.action)
        assertEquals(2, pushCall)
        assertEquals("remote-new", restoredRoute.remoteId)
        assertNotNull(restoredRoute.syncClientId)
        assertEquals(restoredRoute.syncClientId, fixture.syncApi.pushedRoutes[1].clientRouteId)
    }

    @Test
    fun `backup restore clears tombstone for restored route`() = runTest {
        val fixture = SyncFixture()
        fixture.routeDeletionDao.deletions["local-route"] = RouteDeletionEntity(
            clientRouteId = "local-route",
            userId = "user-1",
            remoteRouteId = "remote-route",
            baseUpdatedAt = millis10,
            deletedAt = millis20
        )
        val snapshot = RouteBackupSnapshot(
            exportedAt = millis20,
            sourceUserId = "user-1",
            routes = listOf(
                RouteBackupRoute(
                    route = Route(
                        id = "local-route",
                        userId = "user-1",
                        routeName = "Restored route",
                        geometry = listOf(GeoPoint(60.0, 30.0)),
                        totalDistance = 1.0,
                        createdAt = millis10,
                        updatedAt = millis20,
                        remoteId = "remote-route",
                        remoteUpdatedAt = millis10
                    ),
                    waypoints = emptyList()
                )
            )
        )

        fixture.routeSnapshotStore.importSnapshot("user-1", snapshot)

        assertFalse(fixture.routeDeletionDao.deletions.containsKey("local-route"))
        assertEquals("remote-route", fixture.routeDao.routes.getValue("local-route").remoteId)
    }

    @Test
    fun `backup restore records deletion for synced route missing from snapshot`() = runTest {
        val fixture = SyncFixture()
        fixture.insertLocalRoute(
            id = "local-route",
            remoteId = "remote-route",
            updatedAt = millis10,
            remoteUpdatedAt = millis10,
            syncClientId = "route-sync-local-route"
        )
        val snapshot = RouteBackupSnapshot(
            exportedAt = millis20,
            sourceUserId = "user-1",
            routes = emptyList()
        )

        fixture.routeSnapshotStore.importSnapshot("user-1", snapshot)

        assertFalse(fixture.routeDao.routes.containsKey("local-route"))
        assertEquals("remote-route", fixture.routeDeletionDao.deletions.getValue("route-sync-local-route").remoteRouteId)
    }

    @Test
    fun `sync always ignores demo routes`() = runTest {
        val fixture = SyncFixture()
        fixture.insertLocalRoute(
            id = "route-1",
            routeName = "Карельский трек",
            updatedAt = millis20
        )
        fixture.insertLocalWaypoint(routeId = "route-1", id = "wp-route-1-dangerous")
        fixture.insertLocalRoute(
            id = "local-route",
            routeName = "User route",
            updatedAt = millis20
        )
        fixture.insertLocalWaypoint(routeId = "local-route", id = "local-wp")
        fixture.syncApi.getRoutesResponses += emptyRemote(serverTime = instant10)
        fixture.syncApi.pushRoutesResponse = SyncPushRoutesResponseDto(
            serverTime = instant20,
            results = listOf(
                SyncRoutePushResultResponseDto(
                    clientRouteId = "local-route",
                    status = "APPLIED",
                    route = remoteRoute(
                        id = "remote-route",
                        updatedAt = instant20,
                        waypointId = "remote-wp",
                        routeName = "User route"
                    )
                )
            )
        )
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant20,
            routes = listOf(
                remoteRoute(
                    id = "remote-route",
                    updatedAt = instant20,
                    waypointId = "remote-wp",
                    routeName = "User route"
                ),
                remoteRoute(
                    id = "route-1",
                    updatedAt = instant20,
                    waypointId = "server-demo-wp",
                    routeName = "Карельский трек"
                )
            ),
            deletedRoutes = emptyList(),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )

        val result = fixture.repository.syncAll().getOrThrow()

        assertEquals(SyncAction.UPLOAD, result.action)
        assertEquals(listOf("local-route"), fixture.syncApi.pushedRoutes.map { route -> route.clientRouteId })
        assertTrue(fixture.routeDao.routes.containsKey("route-1"))
        assertTrue(fixture.waypointDao.waypoints.containsKey("wp-route-1-dangerous"))
        assertFalse(fixture.waypointDao.waypoints.containsKey("server-demo-wp"))
    }

    @Test
    fun `sync uploads user route when its name matches demo route`() = runTest {
        val fixture = SyncFixture()
        fixture.insertLocalRoute(
            id = "local-karelian",
            routeName = "Карельский трек",
            updatedAt = millis20
        )
        fixture.insertLocalWaypoint(routeId = "local-karelian", id = "local-wp")
        fixture.syncApi.getRoutesResponses += emptyRemote(serverTime = instant10)
        fixture.syncApi.pushRoutesResponse = SyncPushRoutesResponseDto(
            serverTime = instant20,
            results = listOf(
                SyncRoutePushResultResponseDto(
                    clientRouteId = "local-karelian",
                    status = "APPLIED",
                    route = remoteRoute(
                        id = "remote-karelian",
                        updatedAt = instant20,
                        waypointId = "remote-wp",
                        routeName = "Карельский трек"
                    )
                )
            )
        )
        fixture.syncApi.getRoutesResponses += SyncRoutesResponseDto(
            serverTime = instant20,
            routes = listOf(
                remoteRoute(
                    id = "remote-karelian",
                    updatedAt = instant20,
                    waypointId = "remote-wp",
                    routeName = "Карельский трек"
                )
            ),
            deletedRoutes = emptyList(),
            forecastsIncluded = false,
            forecastStrategy = "NONE"
        )

        val result = fixture.repository.syncAll().getOrThrow()

        assertEquals(SyncAction.UPLOAD, result.action)
        assertEquals(listOf("local-karelian"), fixture.syncApi.pushedRoutes.map { route -> route.clientRouteId })
        assertEquals("remote-karelian", fixture.routeDao.routes.getValue("local-karelian").remoteId)
    }

    private class SyncFixture(
        user: UserProfile = UserProfile(id = "user-1", email = "user@example.com")
    ) {
        val syncApi = FakeSyncApi()
        val routeDao = FakeRouteDao()
        val waypointDao = FakeWaypointDao()
        val weatherForecastDao = FakeWeatherForecastDao(waypointDao)
        val routeDeletionDao = FakeRouteDeletionDao()
        val authRepository = FakeAuthRepository(user)
        val userProfilesRepository = FakeUserProfilesRepository().also {
            it.profiles[user.id] = user
        }
        val routeSnapshotStore = RouteSnapshotStore(
            routeDao = routeDao,
            routeDeletionDao = routeDeletionDao,
            waypointDao = waypointDao,
            weatherForecastDao = weatherForecastDao
        )
        val repository = BackendSyncRepository(
            syncApi = syncApi,
            authRepository = authRepository,
            userProfilesRepository = userProfilesRepository,
            routeSnapshotStore = routeSnapshotStore,
            routeDao = routeDao,
            routeDeletionDao = routeDeletionDao,
            waypointDao = waypointDao,
            weatherForecastDao = weatherForecastDao
        )

        fun insertLocalRoute(
            id: String,
            userId: String = "user-1",
            remoteId: String? = null,
            routeName: String = "Local route",
            updatedAt: Long = millis10,
            remoteUpdatedAt: Long? = null,
            syncClientId: String? = null
        ) {
            routeDao.routes[id] = RouteEntity(
                id = id,
                userId = userId,
                routeName = routeName,
                geometry = listOf(GeoPoint(60.0, 30.0)),
                totalDistance = 1.0,
                routeType = "HIKING",
                createdAt = millis10,
                updatedAt = updatedAt,
                remoteId = remoteId,
                remoteUpdatedAt = remoteUpdatedAt,
                syncClientId = syncClientId
            )
        }

        fun insertLocalWaypoint(routeId: String, id: String) {
            waypointDao.waypoints[id] = WaypointEntity(
                id = id,
                routeId = routeId,
                latitude = 60.0,
                longitude = 30.0,
                pointName = "Camp",
                estimatedArrivalTime = millis20,
                orderIndex = 0
            )
        }

        suspend fun insertLocalForecast(id: String, waypointId: String) {
            weatherForecastDao.upsertAll(
                listOf(
                    WeatherForecastEntity(
                        id = id,
                        waypointId = waypointId,
                        forecastTime = millis20,
                        temperatureC = 8.0,
                        windSpeedMs = 5.0,
                        windDirectionDeg = 180,
                        precipitationProbabilityPct = 15,
                        precipitationIntensityMmH = null,
                        pressureHpa = 1012.0,
                        waveHeightM = null,
                        wavePeriodSeconds = null,
                        sourceType = "AGGREGATED",
                        sourceName = "Local",
                        lastUpdated = millis20,
                        conditionStatus = "FAVORABLE",
                        statusExplanation = null,
                        isPartialData = false,
                        partialDataExplanation = null
                    )
                )
            )
        }
    }

    private class FakeSyncApi : SyncApi {
        val getRoutesResponses = ArrayDeque<SyncRoutesResponseDto>()
        val pushedRoutes = mutableListOf<SyncRouteUpsertRequestDto>()
        val deletedRoutes = mutableListOf<SyncRouteDeleteRequestDto>()
        var getRoutesCalls = 0
        var pushRoutesResponse = SyncPushRoutesResponseDto(serverTime = instant20)
        var pushRoutesHandler: ((List<SyncRouteUpsertRequestDto>) -> SyncPushRoutesResponseDto)? = null
        var deleteRoutesResponse = SyncDeleteRoutesResponseDto(serverTime = instant20)

        override suspend fun getRoutes(updatedAfter: String?): SyncRoutesResponseDto {
            getRoutesCalls += 1
            return getRoutesResponses.removeFirstOrNull() ?: emptyRemote(serverTime = instant20)
        }

        override suspend fun pushRoutes(
            request: List<SyncRouteUpsertRequestDto>
        ): SyncPushRoutesResponseDto {
            pushedRoutes += request
            pushRoutesHandler?.let { handler -> return handler(request) }
            return pushRoutesResponse
        }

        override suspend fun deleteRoutes(
            request: List<SyncRouteDeleteRequestDto>
        ): SyncDeleteRoutesResponseDto {
            deletedRoutes += request
            return deleteRoutesResponse
        }
    }

    private class FakeAuthRepository(user: UserProfile) : AuthRepository {
        private val state = MutableStateFlow<UserProfile?>(user)
        override val currentUser = state

        override suspend fun hasActiveSession(): Boolean = currentUser.value != null
        override suspend fun continueAsGuest(): Result<UserProfile> = Result.success(GuestSession.profile())
        override suspend fun login(email: String, password: String): Result<UserProfile> =
            Result.success(currentUser.value!!)
        override suspend fun register(email: String, password: String): Result<UserProfile> =
            Result.success(currentUser.value!!)
        override suspend fun updateCurrentUserProfile(user: UserProfile) {
            state.value = user
        }
        override suspend fun logout() {
            state.value = null
        }
    }

    private class FakeUserProfilesRepository : UserProfilesRepository {
        val profiles = mutableMapOf<String, UserProfile>()

        override suspend fun getById(userId: String): UserProfile? = profiles[userId]
        override suspend fun getByEmail(email: String): UserProfile? =
            profiles.values.firstOrNull { profile -> profile.email == email }
        override suspend fun upsertProfile(profile: UserProfile) {
            profiles[profile.id] = profile
        }
    }

    private class FakeRouteDao : RouteDao {
        val routes = mutableMapOf<String, RouteEntity>()

        override suspend fun getRoutesByUserId(userId: String): List<RouteEntity> =
            routes.values.filter { route -> route.userId == userId }.sortedByDescending { it.updatedAt }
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
        override suspend fun getWaypointByRouteIdAndId(routeId: String, waypointId: String): WaypointEntity? =
            waypoints[waypointId]?.takeIf { waypoint -> waypoint.routeId == routeId }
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

    private class FakeWeatherForecastDao(
        private val waypointDao: FakeWaypointDao
    ) : WeatherForecastDao {
        private val forecasts = mutableListOf<WeatherForecastEntity>()

        override suspend fun getByWaypointId(waypointId: String): List<WeatherForecastEntity> =
            forecasts.filter { forecast -> forecast.waypointId == waypointId }
        override suspend fun getByRouteId(routeId: String): List<WeatherForecastEntity> {
            val routeWaypointIds = waypointDao.getWaypointIdsByRouteId(routeId).toSet()
            return forecasts.filter { forecast -> forecast.waypointId in routeWaypointIds }
        }
        override suspend fun upsertAll(items: List<WeatherForecastEntity>) {
            forecasts.removeAll { forecast -> items.any { item -> item.id == forecast.id } }
            forecasts += items
        }
        override suspend fun deleteByWaypointId(waypointId: String) {
            forecasts.removeAll { forecast -> forecast.waypointId == waypointId }
        }
        override suspend fun deleteByWaypointIds(waypointIds: List<String>) {
            forecasts.removeAll { forecast -> forecast.waypointId in waypointIds }
        }
    }

    private class FakeRouteDeletionDao : RouteDeletionDao {
        val deletions = mutableMapOf<String, RouteDeletionEntity>()

        override suspend fun getByUserId(userId: String): List<RouteDeletionEntity> =
            deletions.values.filter { deletion -> deletion.userId == userId }
                .sortedBy { deletion -> deletion.deletedAt }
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

    private companion object {
        const val instant10 = "2026-01-01T10:00:00Z"
        const val instant20 = "2026-01-01T10:10:00Z"
        const val millis10 = 1_767_261_600_000L
        const val millis20 = 1_767_262_200_000L

        fun emptyRemote(serverTime: String): SyncRoutesResponseDto {
            return SyncRoutesResponseDto(
                serverTime = serverTime,
                routes = emptyList(),
                deletedRoutes = emptyList(),
                forecastsIncluded = false,
                forecastStrategy = "NONE"
            )
        }

        fun remoteRoute(
            id: String,
            updatedAt: String,
            waypointId: String,
            routeName: String = "Remote route"
        ): RouteResponseDto {
            return RouteResponseDto(
                id = id,
                routeName = routeName,
                geometry = """[{"latitude":60.0,"longitude":30.0}]""",
                totalDistance = 2.0,
                createdAt = instant10,
                updatedAt = updatedAt,
                waypoints = listOf(
                    WaypointResponseDto(
                        id = waypointId,
                        routeId = id,
                        latitude = 60.0,
                        longitude = 30.0,
                        pointName = "Remote camp",
                        estimatedArrivalTime = instant20,
                        orderIndex = 0
                    )
                )
            )
        }
    }
}
