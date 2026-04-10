package com.example.myapplication.feature.splash

enum class SplashDestination {
    LOGIN,
    ROUTES
}

data class SplashUiState(
    val isLoading: Boolean = true,
    val destination: SplashDestination? = null,
    val errorMessage: String? = null
)
