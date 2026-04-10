package com.example.myapplication.feature.settings

data class SettingsUiState(
    val currentEmail: String = "",
    val isLoggingOut: Boolean = false,
    val logoutCompleted: Boolean = false,
    val errorMessage: String? = null
)
