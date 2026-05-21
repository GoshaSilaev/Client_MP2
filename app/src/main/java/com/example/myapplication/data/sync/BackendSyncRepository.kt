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
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.entity.RouteDeletionEntity
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.local.seed.DemoRoutes
import com.example.myapplication.data.remote.BackendTime
import com.example.myapplication.data.remote.api.SyncApi
import com.example.myapplication.data.remote.dto.RouteResponseDto
import com.example.myapplication.data.remote.dto.SyncRoutePushResultResponseDto
import com.example.myapplication.data.remote.dto.SyncRouteUpsertRequestDto
import com.example.myapplication.data.remote.dto.SyncRoutesResponseDto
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
    private val weatherForecastDao: WeatherForecastDao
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
            val pendingDeletes = getActivePendingDeletes(
                userId = currentUser.id,
                localSnapshot = localSnapshot
            )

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
            val pendingDeletes = getActivePendingDeletes(
                userId = currentUser.id,
                localSnapshot = localSnapshot
            )
            val remote = syncApi.getRoutes().withoutDemoRoutesForBackendSync()
            val remoteSummary = summarizeRemote(remote)
            val action = if (pendingDeletes.isNotEmpty()) {
                SyncAction.UPLOAD
            } else {
                SyncPlanResolver.resolve(local = localSummary, remote = remoteSummary)
            }

            var pushResult = PushLocalRoutesResult()
            val appliedRemote = when (action) {
                SyncAction.UPLOAD -> {
                    pushResult = pushLocalRoutes(localSnapshot)
                    pushLocalDeletes(currentUser.id, pendingDeletes)
                    syncApi.getRoutes().withoutDemoRoutesForBackendSync()
                }

                SyncAction.DOWNLOAD -> remote
                SyncAction.NO_CHANGES -> remote
            }

            applyRemoteDeletions(
                userId = currentUser.id,
                remote = appliedRemote,
                ignoredRemoteRouteIds = pushResult.replacedRemoteIds
            )
            applyRemoteRoutes(
                userId = currentUser.id,
                remoteRoutes = appliedRemote.routes,
                localRouteIdsByRemoteId = pushResult.localRouteIdsByRemoteId,
                syncClientIdsByRemoteId = pushResult.syncClientIdsByRemoteId,
                localWaypointIdsByRemoteWaypointId = pushResult.localWaypointIdsByRemoteWaypointId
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

    private suspend fun pushLocalRoutes(snapshot: RouteBackupSnapshot): PushLocalRoutesResult {
        if (snapshot.routes.isEmpty()) return PushLocalRoutesResult()
        val requestContexts = snapshot.routes.map { routeItem ->
            val request = routeItem.toBackendSyncUpsertRequest()
            PushRouteRequestContext(
                routeItem = routeItem,
                localRouteId = routeItem.route.id,
                syncClientId = request.clientRouteId,
                request = request
            )
        }
        val contextsByClientRouteId = requestContexts
            .associateBy { context -> context.request.clientRouteId }
            .toMutableMap()
        val initialResponse = syncApi.pushRoutes(requestContexts.map { context -> context.request })
        val retryContexts = initialResponse.results
            .filter { result -> result.isRestoreCreateConflict }
            .mapNotNull { result ->
                val context = contextsByClientRouteId[result.clientRouteId] ?: return@mapNotNull null
                val retryClientRouteId = restoredSyncClientRouteId(context.localRouteId)
                context.copy(
                    syncClientId = retryClientRouteId,
                    request = context.request.copy(
                        clientRouteId = retryClientRouteId,
                        routeId = null,
                        baseUpdatedAt = null
                    )
                )
            }
        retryContexts.forEach { context ->
            contextsByClientRouteId[context.request.clientRouteId] = context
        }
        val retriedClientRouteIds = retryContexts.map { context -> context.localRouteId }.toSet()
        val responseResults = if (retryContexts.isEmpty()) {
            initialResponse.results
        } else {
            val retryResponse = syncApi.pushRoutes(retryContexts.map { context -> context.request })
            initialResponse.results.filterNot { result ->
                result.isRestoreCreateConflict &&
                    contextsByClientRouteId[result.clientRouteId]?.localRouteId in retriedClientRouteIds
            } + retryResponse.results
        }
        val conflicts = responseResults.filter { result -> result.status != "APPLIED" }
        if (conflicts.isNotEmpty()) {
            throw IllegalStateException(
                BackendSyncErrorMessages.routePushConflicts(responseResults)
            )
        }
        val localRouteIdsByRemoteId = mutableMapOf<String, String>()
        val syncClientIdsByRemoteId = mutableMapOf<String, String>()
        val localWaypointIdsByRemoteWaypointId = mutableMapOf<String, String>()
        responseResults.forEach { result ->
            val route = result.route
                ?: throw IllegalStateException(
                    BackendSyncErrorMessages.appliedWithoutRoute(result.clientRouteId)
                )
            val context = contextsByClientRouteId[result.clientRouteId]
            val localRouteId = context?.localRouteId ?: result.clientRouteId
            localRouteIdsByRemoteId[route.id] = localRouteId
            context?.syncClientId?.let { syncClientId ->
                syncClientIdsByRemoteId[route.id] = syncClientId
            }
            if (context != null) {
                localWaypointIdsByRemoteWaypointId += context.routeItem.localWaypointIdsByRemoteWaypointId(route)
            }
        }
        return PushLocalRoutesResult(
            localRouteIdsByRemoteId = localRouteIdsByRemoteId,
            syncClientIdsByRemoteId = syncClientIdsByRemoteId,
            replacedRemoteIds = retryContexts
                .mapNotNull { context -> context.routeItem.route.remoteId }
                .toSet(),
            localWaypointIdsByRemoteWaypointId = localWaypointIdsByRemoteWaypointId
        )
    }

    private suspend fun applyRemoteRoutes(
        userId: String,
        remoteRoutes: List<RouteResponseDto>,
        localRouteIdsByRemoteId: Map<String, String> = emptyMap(),
        syncClientIdsByRemoteId: Map<String, String> = emptyMap(),
        localWaypointIdsByRemoteWaypointId: Map<String, String> = emptyMap()
    ) {
        remoteRoutes.forEach { remote ->
            val existing = findLocalRoute(userId = userId, remoteRouteId = remote.id)
            val localRouteId = existing?.id
                ?: localRouteIdsByRemoteId[remote.id]
                ?: remote.id
            val syncedRoute = remote.toSyncedRoute(
                userId = userId,
                localRouteId = localRouteId,
                syncClientId = existing?.syncClientId ?: syncClientIdsByRemoteId[remote.id]
            )
            routeDao.upsert(syncedRoute.toEntity())

            val existingWaypointIds = waypointDao.getWaypointIdsByRouteId(localRouteId)
            val syncedWaypoints = remote.waypoints
                .sortedBy { waypoint -> waypoint.orderIndex }
                .map { waypoint -> waypoint.toLocalWaypoint(localRouteId).toEntity() }
            val remoteWaypointIds = remote.waypoints.map { waypoint -> waypoint.id }.toSet()
            waypointDao.upsertAll(syncedWaypoints)
            migrateForecastsForReassignedWaypoints(
                existingWaypointIds = existingWaypointIds,
                remoteWaypointIds = remoteWaypointIds,
                localWaypointIdsByRemoteWaypointId = localWaypointIdsByRemoteWaypointId
            )
            existingWaypointIds
                .filterNot { waypointId -> waypointId in remoteWaypointIds }
                .forEach { waypointId ->
                    waypointDao.deleteByRouteIdAndWaypointId(localRouteId, waypointId)
                }
        }
    }

    private suspend fun migrateForecastsForReassignedWaypoints(
        existingWaypointIds: List<String>,
        remoteWaypointIds: Set<String>,
        localWaypointIdsByRemoteWaypointId: Map<String, String>
    ) {
        val existingWaypointIdSet = existingWaypointIds.toSet()
        localWaypointIdsByRemoteWaypointId.forEach { (remoteWaypointId, localWaypointId) ->
            if (remoteWaypointId == localWaypointId) return@forEach
            if (remoteWaypointId !in remoteWaypointIds || localWaypointId !in existingWaypointIdSet) {
                return@forEach
            }
            val forecasts = weatherForecastDao.getByWaypointId(localWaypointId)
            if (forecasts.isNotEmpty()) {
                weatherForecastDao.upsertAll(
                    forecasts.map { forecast -> forecast.copy(waypointId = remoteWaypointId) }
                )
            }
        }
    }

    private suspend fun applyRemoteDeletions(
        userId: String,
        remote: SyncRoutesResponseDto,
        ignoredRemoteRouteIds: Set<String> = emptySet()
    ) {
        remote.deletedRoutes.forEach { deleted ->
            if (deleted.routeId in ignoredRemoteRouteIds) return@forEach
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
        return copy(
            routes = routes.filterNot { routeItem ->
                routeItem.isDemoRouteForBackendSync()
            }
        )
    }

    private suspend fun List<RouteDeletionEntity>.withoutDemoDeletesForBackendSync(): List<RouteDeletionEntity> {
        return filterNot { deletion ->
            DemoRoutes.isDemoRouteId(deletion.clientRouteId)
        }
    }

    private suspend fun getActivePendingDeletes(
        userId: String,
        localSnapshot: RouteBackupSnapshot
    ): List<RouteDeletionEntity> {
        val deletions = routeDeletionDao
            .getByUserId(userId)
            .withoutDemoDeletesForBackendSync()
        if (deletions.isEmpty()) return deletions

        val activeDeletes = deletions.filterNot { deletion ->
            deletion.hasRoutePresentLocally(localSnapshot)
        }
        val activeClientRouteIds = activeDeletes.map { deletion -> deletion.clientRouteId }.toSet()
        deletions
            .filterNot { deletion -> deletion.clientRouteId in activeClientRouteIds }
            .forEach { deletion ->
                routeDeletionDao.deleteByUserIdAndClientRouteId(
                    userId = userId,
                    clientRouteId = deletion.clientRouteId
                )
            }
        return activeDeletes
    }

    private fun RouteDeletionEntity.hasRoutePresentLocally(
        localSnapshot: RouteBackupSnapshot
    ): Boolean {
        val localClientRouteIds = localSnapshot.routes.flatMap { item ->
            listOfNotNull(item.route.id, item.route.syncClientId)
        }.toSet()
        val localRemoteRouteIds = localSnapshot.routes
            .mapNotNull { item -> item.route.remoteId }
            .toSet()
        return clientRouteId in localClientRouteIds || remoteRouteId in localRemoteRouteIds
    }

    private suspend fun SyncRoutesResponseDto.withoutDemoRoutesForBackendSync(): SyncRoutesResponseDto {
        return copy(
            routes = routes.filterNot { route ->
                DemoRoutes.isLikelyDemoRoute(route.id)
            },
            deletedRoutes = deletedRoutes.filterNot { deleted ->
                DemoRoutes.isDemoRouteId(deleted.routeId)
            }
        )
    }

    private fun RouteBackupRoute.isDemoRouteForBackendSync(): Boolean {
        return DemoRoutes.isLikelyDemoRoute(route.id)
    }

    private fun RouteBackupRoute.toBackendSyncUpsertRequest(): SyncRouteUpsertRequestDto {
        val request = toSyncUpsertRequestDto()
        return request.copy(
            clientRouteId = route.syncClientId ?: request.clientRouteId
        )
    }

    private val SyncRoutePushResultResponseDto.isRestoreCreateConflict: Boolean
        get() = status != "APPLIED" &&
            (conflictCode == "DELETED_ON_SERVER" || conflictCode == "SERVER_ROUTE_MISSING")

    private fun restoredSyncClientRouteId(localRouteId: String): String {
        return "$localRouteId-restore-${System.currentTimeMillis()}".syncClientRouteId()
    }

    private fun String.syncClientRouteId(): String {
        if (startsWith(SYNC_CLIENT_ID_PREFIX) && length <= MAX_SYNC_CLIENT_ID_LENGTH) {
            return this
        }
        val hash = Integer.toHexString(hashCode())
        val suffix = "-$hash"
        val maxBodyLength = MAX_SYNC_CLIENT_ID_LENGTH - SYNC_CLIENT_ID_PREFIX.length - suffix.length
        return SYNC_CLIENT_ID_PREFIX + take(maxBodyLength.coerceAtLeast(1)) + suffix
    }

    private fun RouteBackupRoute.localWaypointIdsByRemoteWaypointId(
        remoteRoute: RouteResponseDto
    ): Map<String, String> {
        val localWaypoints = waypoints
            .sortedBy { item -> item.waypoint.orderIndex }
            .toMutableList()
        val matchedLocalIds = mutableSetOf<String>()
        return remoteRoute.waypoints
            .sortedBy { waypoint -> waypoint.orderIndex }
            .mapNotNull { remoteWaypoint ->
                val localWaypoint = localWaypoints.firstOrNull { item ->
                    item.waypoint.id !in matchedLocalIds && item.waypoint.id == remoteWaypoint.id
                } ?: localWaypoints.firstOrNull { item ->
                    item.waypoint.id !in matchedLocalIds &&
                        item.waypoint.orderIndex == remoteWaypoint.orderIndex &&
                        item.waypoint.hasSamePosition(remoteWaypoint) &&
                        item.waypoint.pointName == remoteWaypoint.pointName
                } ?: localWaypoints.firstOrNull { item ->
                    item.waypoint.id !in matchedLocalIds &&
                        item.waypoint.orderIndex == remoteWaypoint.orderIndex &&
                        item.waypoint.hasSamePosition(remoteWaypoint)
                } ?: localWaypoints.firstOrNull { item ->
                    item.waypoint.id !in matchedLocalIds &&
                        item.waypoint.orderIndex == remoteWaypoint.orderIndex &&
                        item.waypoint.pointName == remoteWaypoint.pointName
                } ?: localWaypoints.firstOrNull { item ->
                    item.waypoint.id !in matchedLocalIds &&
                        item.waypoint.orderIndex == remoteWaypoint.orderIndex
                }
                localWaypoint?.let { item ->
                    matchedLocalIds += item.waypoint.id
                    remoteWaypoint.id to item.waypoint.id
                }
            }
            .toMap()
    }

    private fun com.example.myapplication.model.Waypoint.hasSamePosition(
        remoteWaypoint: com.example.myapplication.data.remote.dto.WaypointResponseDto
    ): Boolean {
        return latitude == remoteWaypoint.latitude && longitude == remoteWaypoint.longitude
    }

    private data class PushLocalRoutesResult(
        val localRouteIdsByRemoteId: Map<String, String> = emptyMap(),
        val syncClientIdsByRemoteId: Map<String, String> = emptyMap(),
        val replacedRemoteIds: Set<String> = emptySet(),
        val localWaypointIdsByRemoteWaypointId: Map<String, String> = emptyMap()
    )

    private data class PushRouteRequestContext(
        val routeItem: RouteBackupRoute,
        val localRouteId: String,
        val syncClientId: String,
        val request: SyncRouteUpsertRequestDto
    )

    private companion object {
        const val BACKEND_SYNC_PATH = "backend:/api/sync/routes"
        const val SYNC_CLIENT_ID_PREFIX = "route-sync-"
        const val MAX_SYNC_CLIENT_ID_LENGTH = 255
    }
}
