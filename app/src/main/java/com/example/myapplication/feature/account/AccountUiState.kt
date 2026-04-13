package com.example.myapplication.feature.account

data class AccountUiState(
    val isLoading: Boolean = true,
    val isAuthorized: Boolean = false,
    val userId: String = "",
    val email: String = "",
    val lastSyncTimestamp: Long? = null,
    val routeCount: Int = 0,
    val waypointCount: Int = 0,
    val routeSummaries: List<String> = emptyList(),
    val isLoggingOut: Boolean = false,
    val logoutCompleted: Boolean = false,
    val errorMessage: String? = null
)
