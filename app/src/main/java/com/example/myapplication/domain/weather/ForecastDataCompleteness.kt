package com.example.myapplication.domain.weather

import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast

fun WeatherForecast.hasPartialData(): Boolean {
    return isPartialData || !coverageWarning.isNullOrBlank()
}

fun WaypointForecastBundle.hasPartialData(): Boolean {
    val aggregated = aggregatedForecast
    return if (aggregated != null) {
        aggregated.hasPartialData()
    } else {
        sourceForecasts.any(WeatherForecast::hasPartialData)
    }
}

fun WaypointForecastBundle.partialDataExplanation(): String? {
    return aggregatedForecast?.coverageWarning
        ?: aggregatedForecast?.partialDataExplanation
        ?: sourceForecasts.firstNotNullOfOrNull { forecast -> forecast.partialDataExplanation }
}
