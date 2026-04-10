package com.example.myapplication.feature.settings

data class SettingsUiState(
    val currentEmail: String = "",
    val isFirstLaunch: Boolean = true,
    val demoDataEnabled: Boolean = true,
    val useImperialUnits: Boolean = false,
    val isUpdatingSettings: Boolean = false,
    val isLoggingOut: Boolean = false,
    val logoutCompleted: Boolean = false,
    val errorMessage: String? = null
)
