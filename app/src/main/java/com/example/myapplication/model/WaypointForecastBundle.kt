package com.example.myapplication.model

data class WaypointForecastBundle(
    val waypointId: String,
    val sourceForecasts: List<WeatherForecast>,
    val aggregatedForecast: WeatherForecast?,
    val isStale: Boolean = false,
    val message: String? = null
)
