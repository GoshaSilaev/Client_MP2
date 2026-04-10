package com.example.myapplication.feature.weather.details

import com.example.myapplication.model.WeatherForecast

sealed interface WeatherDetailsUiState {
    data object Loading : WeatherDetailsUiState
    data class Content(
        val waypointName: String,
        val forecast: WeatherForecast
    ) : WeatherDetailsUiState

    data class Empty(val waypointName: String) : WeatherDetailsUiState
    data class Error(val message: String) : WeatherDetailsUiState
}
