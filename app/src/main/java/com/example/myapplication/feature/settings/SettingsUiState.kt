package com.example.myapplication.feature.settings

import com.example.myapplication.data.mock.MockForecastMode

data class SettingsUiState(
    val currentEmail: String = "",
    val isFirstLaunch: Boolean = true,
    val demoDataEnabled: Boolean = false,
    val useImperialUnits: Boolean = false,
    val mockForecastMode: MockForecastMode = MockForecastMode.AUTO,
    val isUpdatingSettings: Boolean = false,
    val isLoggingOut: Boolean = false,
    val logoutCompleted: Boolean = false,
    val errorMessage: String? = null
)
