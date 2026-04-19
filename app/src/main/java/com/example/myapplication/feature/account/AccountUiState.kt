package com.example.myapplication.feature.account

import com.example.myapplication.data.sync.SyncAction

data class AccountUiState(
    val isLoading: Boolean = true,
    val isAuthorized: Boolean = false,
    val isGuestMode: Boolean = false,
    val userId: String = "",
    val email: String = "",
    val editableEmail: String = "",
    val editableEmailError: String? = null,
    val lastSyncTimestamp: Long? = null,
    val routeCount: Int = 0,
    val waypointCount: Int = 0,
    val forecastCount: Int = 0,
    val pendingSyncCount: Int = 0,
    val mockCloudRouteCount: Int = 0,
    val mockCloudWaypointCount: Int = 0,
    val mockCloudForecastCount: Int = 0,
    val mockCloudLatestContentTimestamp: Long? = null,
    val mockCloudFilePath: String? = null,
    val nextSyncAction: SyncAction? = null,
    val syncPreviewErrorMessage: String? = null,
    val routeSummaries: List<String> = emptyList(),
    val isUpdatingProfile: Boolean = false,
    val isSyncing: Boolean = false,
    val isExportingBackup: Boolean = false,
    val isImportingBackup: Boolean = false,
    val backupFilePath: String? = null,
    val backupExportedAt: Long? = null,
    val backupRouteCount: Int = 0,
    val backupWaypointCount: Int = 0,
    val backupForecastCount: Int = 0,
    val isLoggingOut: Boolean = false,
    val logoutCompleted: Boolean = false,
    val infoMessage: String? = null,
    val errorMessage: String? = null
)
