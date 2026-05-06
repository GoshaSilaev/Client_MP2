package com.example.myapplication.data.sync

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.backup.RouteBackupRoute
import com.example.myapplication.data.backup.RouteBackupSnapshot
import com.example.myapplication.data.backup.RouteBackupWaypoint
import com.example.myapplication.data.backup.RouteSnapshotStore
import com.example.myapplication.data.local.db.dao.RouteDeletionDao
import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.data.remote.BackendTime
import com.example.myapplication.data.remote.api.SyncApi
import com.example.myapplication.data.remote.dto.RouteResponseDto
import com.example.myapplication.data.remote.dto.SyncRoutesResponseDto
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.userprofile.UserProfilesRepository
import com.example.myapplication.model.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackendSyncRepository(
    private val syncApi: SyncApi,
    private val authRepository: AuthRepository,
    private val userProfilesRepository: UserProfilesRepository,
    private val routeSnapshotStore: RouteSnapshotStore,
    private val routeDao: RouteDao,
    private val routeDeletionDao: RouteDeletionDao,
    private val waypointDao: WaypointDao,
    private val settingsRepository: SettingsRepository? = null
) : SyncRepository {

    override suspend fun getSyncPreview(): Result<SyncPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = authRepository.currentUser.value
                ?: throw IllegalStateException("Активная сессия не найдена")
            val localSnapshot = routeSnapshotStore
                .buildSnapshot(currentUser.id)
                .withoutForecasts()
                .withoutDemoRoutesForBackendSync()
            val localSummary = routeSnapshotStore.summarize(localSnapshot)
            val pendingDeletes = routeDeletionDao
                .getByUserId(currentUser.id)
                .withoutDemoDeletesForBackendSync()

            if (GuestSession.isGuest(currentUser)) {
                return@runCatching SyncPreview(
                    localSummary = localSummary,
                    remoteSummary = null,
                    suggestedAction = SyncAction.NO_CHANGES,
                    remoteFilePath = BACKEND_SYNC_PATH
                )
            }

            val remote = syncApi.getRoutes().withoutDemoRoutesForBackendSync()
            val remoteSummary = summarizeRemote(remote)
            SyncPreview(
                localSummary = localSummary,
                remoteSummary = remoteSummary,
                suggestedAction = if (pendingDeletes.isNotEmpty()) {
                    SyncAction.UPLOAD
                } else {
                    SyncPlanResolver.resolve(
                        local = localSummary,
                        remote = remoteSummary
                    )
                },
                remoteFilePath = BACKEND_SYNC_PATH
            )
        }
    }

    override suspend fun syncAll(): Result<SyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val currentUser = authRepository.currentUser.value
                ?: throw IllegalStateException("Активная сессия не найдена")
            check(!GuestSession.isGuest(currentUser)) {
                "Гостевой режим не поддерживает синхронизацию"
            }

            val localSnapshot = routeSnapshotStore
                .buildSnapshot(currentUser.id)
                .withoutForecasts()
                .withoutDemoRoutesForBackendSync()
            val localSummary = routeSnapshotStore.summarize(localSnapshot)
            val pendingDeletes = routeDeletionDao
                .getByUserId(currentUser.id)
                .withoutDemoDeletesForBackendSync()
            val remote = syncApi.getRoutes().withoutDemoRoutesForBackendSync()
            val remoteSummary = summarizeRemote(remote)
            val action = if (pendingDeletes.isNotEmpty()) {
                SyncAction.UPLOAD
            } else {
                SyncPlanResolver.resolve(local = localSummary, remote = remoteSummary)
            }

            val localRouteIdsByRemoteId = mutableMapOf<String, String>()
            val appliedRemote = when (action) {
                SyncAction.UPLOAD -> {
                    localRouteIdsByRemoteId.putAll(pushLocalRoutes(localSnapshot))
                    pushLocalDeletes(currentUser.id, pendingDeletes)
                    syncApi.getRoutes().withoutDemoRoutesForBackendSync()
                }

                SyncAction.DOWNLOAD -> remote
                SyncAction.NO_CHANGES -> remote
            }

            applyRemoteDeletions(currentUser.id, appliedRemote)
            applyRemoteRoutes(
                userId = currentUser.id,
                remoteRoutes = appliedRemote.routes,
                localRouteIdsByRemoteId = localRouteIdsByRemoteId
            )

            val completedAt = BackendTime.parseMillis(appliedRemote.serverTime)
            val latestLocal = routeSnapshotStore
                .buildSnapshot(currentUser.id)
                .withoutForecasts()
            val appliedSummary = routeSnapshotStore.summarize(latestLocal)
            val updatedUser = currentUser.copy(lastSyncTimestamp = completedAt)
            userProfilesRepository.upsertProfile(updatedUser)
            authRepository.updateCurrentUserProfile(updatedUser)

            SyncResult(
                action = action,
                routeCount = appliedSummary.routeCount,
                waypointCount = appliedSummary.waypointCount,
                forecastCount = appliedSummary.forecastCount,
                completedAt = completedAt,
                remoteFilePath = BACKEND_SYNC_PATH
            )
        }
    }

    private suspend fun pushLocalDeletes(
        userId: String,
        deletions: List<RouteDeletionEntity>
    ) {
        if (deletions.isEmpty()) return
        val response = syncApi.deleteRoutes(
            deletions.map { deletion -> deletion.toSyncDeleteRequestDto() }
        )
        val conflicts = response.results.filter { result -> result.status != "APPLIED" }
        if (conflicts.isNotEmpty()) {
            throw IllegalStateException(
                BackendSyncErrorMessages.routeDeleteConflicts(response.results)
            )
        }
        response.results.forEach { result ->
            routeDeletionDao.deleteByUserIdAndClientRouteId(
                userId = userId,
                clientRouteId = result.clientRouteId
            )
        }
    }

    private suspend fun pushLocalRoutes(snapshot: RouteBackupSnapshot): Map<String, String> {
        if (snapshot.routes.isEmpty()) return emptyMap()
        val response = syncApi.pushRoutes(
            snapshot.routes.map { route -> route.toSyncUpsertRequestDto() }
        )
        val conflicts = response.results.filter { result -> result.status != "APPLIED" }
        if (conflicts.isNotEmpty()) {
            throw IllegalStateException(
                BackendSyncErrorMessages.routePushConflicts(response.results)
            )
        }
        return response.results.associate { result ->
            val route = result.route
                ?: throw IllegalStateException(
                    BackendSyncErrorMessages.appliedWithoutRoute(result.clientRouteId)
                )
            route.id to result.clientRouteId
        }
    }

    private suspend fun applyRemoteRoutes(
        userId: String,
        remoteRoutes: List<RouteResponseDto>,
        localRouteIdsByRemoteId: Map<String, String> = emptyMap()
    ) {
        remoteRoutes.forEach { remote ->
            val existing = findLocalRoute(userId = userId, remoteRouteId = remote.id)
            val localRouteId = existing?.id
                ?: localRouteIdsByRemoteId[remote.id]
                ?: remote.id
            val syncedRoute = remote.toSyncedRoute(
                userId = userId,
                localRouteId = localRouteId,
                routeType = existing?.routeType ?: com.example.myapplication.model.RouteType.HIKING
            )
            routeDao.upsert(syncedRoute.toEntity())

            val existingWaypointIds = waypointDao.getWaypointIdsByRouteId(localRouteId)
            val remoteWaypointIds = remote.waypoints.map { waypoint -> waypoint.id }.toSet()
            existingWaypointIds
                .filterNot { waypointId -> waypointId in remoteWaypointIds }
                .forEach { waypointId ->
                    waypointDao.deleteByRouteIdAndWaypointId(localRouteId, waypointId)
                }

            waypointDao.upsertAll(
                remote.waypoints
                    .sortedBy { waypoint -> waypoint.orderIndex }
                    .map { waypoint -> waypoint.toLocalWaypoint(localRouteId).toEntity() }
            )
        }
    }

    private suspend fun applyRemoteDeletions(
        userId: String,
        remote: SyncRoutesResponseDto
    ) {
        remote.deletedRoutes.forEach { deleted ->
            val existing = findLocalRoute(userId = userId, remoteRouteId = deleted.routeId)
            if (existing != null) {
                routeDao.deleteByUserIdAndRouteId(userId, existing.id)
            }
        }
    }

    private suspend fun findLocalRoute(
        userId: String,
        remoteRouteId: String
    ): Route? {
        return routeDao.getRouteByRemoteId(userId, remoteRouteId)?.toDomain()
            ?: routeDao.getRouteById(userId, remoteRouteId)?.toDomain()
    }

    private fun summarizeRemote(remote: SyncRoutesResponseDto): SyncSnapshotSummary {
        val latestTimestamp = remote.routes
            .map { route -> BackendTime.parseMillis(route.updatedAt) }
            .maxOrNull()
        return SyncSnapshotSummary(
            routeCount = remote.routes.size,
            waypointCount = remote.routes.sumOf { route -> route.waypoints.size },
            forecastCount = 0,
            latestContentTimestamp = latestTimestamp
        )
    }

    private fun RouteBackupSnapshot.withoutForecasts(): RouteBackupSnapshot {
        return copy(
            routes = routes.map { routeItem ->
                RouteBackupRoute(
                    route = routeItem.route,
                    waypoints = routeItem.waypoints.map { waypointItem ->
                        RouteBackupWaypoint(
                            waypoint = waypointItem.waypoint,
                            forecasts = emptyList()
                        )
                    }
                )
            }
        )
    }

    private suspend fun RouteBackupSnapshot.withoutDemoRoutesForBackendSync(): RouteBackupSnapshot {
        if (!shouldSkipDemoRoutesInBackendSync()) return this
        return copy(
            routes = routes.filterNot { routeItem ->
                routeItem.isDemoRouteForBackendSync()
            }
        )
    }

    private suspend fun List<RouteDeletionEntity>.withoutDemoDeletesForBackendSync(): List<RouteDeletionEntity> {
        if (!shouldSkipDemoRoutesInBackendSync()) return this
        return filterNot { deletion ->
            MockScenarioCatalog.isDemoRouteId(deletion.clientRouteId)
        }
    }

    private suspend fun SyncRoutesResponseDto.withoutDemoRoutesForBackendSync(): SyncRoutesResponseDto {
        if (!shouldSkipDemoRoutesInBackendSync()) return this
        return copy(
            routes = routes.filterNot { route ->
                MockScenarioCatalog.isDemoRouteId(route.id) ||
                    MockScenarioCatalog.isDemoRouteName(route.routeName)
            },
            deletedRoutes = deletedRoutes.filterNot { deleted ->
                MockScenarioCatalog.isDemoRouteId(deleted.routeId)
            }
        )
    }

    private suspend fun shouldSkipDemoRoutesInBackendSync(): Boolean {
        return settingsRepository?.getSettings()?.demoDataEnabled == true
    }

    private fun RouteBackupRoute.isDemoRouteForBackendSync(): Boolean {
        return MockScenarioCatalog.isDemoRouteId(route.id) ||
            MockScenarioCatalog.isDemoRouteName(route.routeName)
    }

    private companion object {
        const val BACKEND_SYNC_PATH = "backend:/api/sync/routes"
    }
}
