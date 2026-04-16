package com.example.myapplication.data.sync

enum class SyncAction {
    UPLOAD,
    DOWNLOAD,
    NO_CHANGES
}

data class SyncSnapshotSummary(
    val routeCount: Int,
    val waypointCount: Int,
    val forecastCount: Int,
    val latestContentTimestamp: Long?
) {
    val isEmpty: Boolean
        get() = routeCount == 0 && waypointCount == 0 && forecastCount == 0
}

data class SyncResult(
    val action: SyncAction,
    val routeCount: Int,
    val waypointCount: Int,
    val forecastCount: Int,
    val completedAt: Long,
    val remoteFilePath: String
)

data class SyncPreview(
    val localSummary: SyncSnapshotSummary,
    val remoteSummary: SyncSnapshotSummary?,
    val suggestedAction: SyncAction,
    val remoteFilePath: String
)

interface SyncRepository {
    suspend fun syncAll(): Result<SyncResult>
    suspend fun getSyncPreview(): Result<SyncPreview>
}
