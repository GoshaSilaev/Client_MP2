package com.example.myapplication.feature.splash

enum class SplashDestination {
    LOGIN,
    MAP_HOME
}

data class SplashUiState(
    val isLoading: Boolean = true,
    val destination: SplashDestination? = null,
    val statusMessage: String = "Инициализация локальной сессии и восстановление сохраненных данных...",
    val errorMessage: String? = null
)
