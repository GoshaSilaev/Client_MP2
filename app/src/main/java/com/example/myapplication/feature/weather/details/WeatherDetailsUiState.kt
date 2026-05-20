package com.example.myapplication.feature.weather.details

import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherForecast

sealed interface WeatherDetailsUiState {
    data object Loading : WeatherDetailsUiState
    data class Content(
        val waypointName: String,
        val latitude: Double,
        val longitude: Double,
        val routeType: RouteType? = null,
        val aggregatedForecast: WeatherForecast?,
        val sourceForecasts: List<WeatherForecast>,
        val statusExplanation: String,
        val hasPartialData: Boolean = false,
        val partialDataMessage: String? = null,
        val isStale: Boolean = false,
        val message: String? = null,
        val forecastEditMessage: String? = null,
        val isForecastOutdated: Boolean = false,
        val isRefreshing: Boolean = false,
        val refreshMessage: String? = null,
        val needsMapHomeRefresh: Boolean = false
    ) : WeatherDetailsUiState

    data class Empty(val waypointName: String) : WeatherDetailsUiState
    data class Error(val message: String) : WeatherDetailsUiState
}
