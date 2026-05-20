package com.example.myapplication.feature.splash

enum class SplashDestination {
    LOGIN,
    MAP_HOME
}

data class SplashUiState(
    val isLoading: Boolean = true,
    val destination: SplashDestination? = null,
    val statusMessage: String = "Подготовка приложения и восстановление сохраненных данных...",
    val errorMessage: String? = null
)
