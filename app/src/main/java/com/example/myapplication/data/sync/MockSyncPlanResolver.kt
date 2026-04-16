package com.example.myapplication.data.sync

object MockSyncPlanResolver {

    fun resolve(
        local: SyncSnapshotSummary,
        remote: SyncSnapshotSummary?
    ): SyncAction {
        if (remote == null) return SyncAction.UPLOAD

        if (local.isEmpty && remote.isEmpty) return SyncAction.NO_CHANGES
        if (local.isEmpty && !remote.isEmpty) return SyncAction.DOWNLOAD
        if (!local.isEmpty && remote.isEmpty) return SyncAction.UPLOAD

        val localTimestamp = local.latestContentTimestamp ?: 0L
        val remoteTimestamp = remote.latestContentTimestamp ?: 0L
        return when {
            localTimestamp > remoteTimestamp -> SyncAction.UPLOAD
            remoteTimestamp > localTimestamp -> SyncAction.DOWNLOAD
            local.routeCount > remote.routeCount -> SyncAction.UPLOAD
            remote.routeCount > local.routeCount -> SyncAction.DOWNLOAD
            local.waypointCount > remote.waypointCount -> SyncAction.UPLOAD
            remote.waypointCount > local.waypointCount -> SyncAction.DOWNLOAD
            local.forecastCount > remote.forecastCount -> SyncAction.UPLOAD
            remote.forecastCount > local.forecastCount -> SyncAction.DOWNLOAD
            else -> SyncAction.NO_CHANGES
        }
    }
}
