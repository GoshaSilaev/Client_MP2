package com.example.myapplication.domain.weather

import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast

fun WeatherForecast.hasPartialData(): Boolean {
    return isPartialData
}

fun WaypointForecastBundle.hasPartialData(): Boolean {
    return listOfNotNull(aggregatedForecast)
        .plus(sourceForecasts)
        .any(WeatherForecast::hasPartialData)
}

fun WaypointForecastBundle.partialDataExplanation(): String? {
    val notes = buildList {
        aggregatedForecast?.partialDataExplanation?.let(::add)
        sourceForecasts.mapNotNullTo(this) { forecast -> forecast.partialDataExplanation }
    }.distinct()
    return notes.firstOrNull()
}
