package com.example.myapplication.domain.weather

import com.example.myapplication.model.WeatherConditionStatus

data class RouteWeatherSummary(
    val status: WeatherConditionStatus?,
    val isStale: Boolean,
    val summaryText: String
)
