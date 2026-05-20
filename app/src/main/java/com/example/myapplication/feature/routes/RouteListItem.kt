package com.example.myapplication.feature.routes

import com.example.myapplication.model.Route
import com.example.myapplication.model.WeatherConditionStatus

data class WaypointMapMarker(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val status: WeatherConditionStatus?,
    val statusExplanation: String? = null,
    val forecastMessage: String? = null,
    val forecastEditMessage: String? = null,
    val isForecastOutdated: Boolean = false
)

data class RouteListItem(
    val route: Route,
    val waypointCount: Int,
    val isPendingSync: Boolean = false,
    val weatherStatus: WeatherConditionStatus? = null,
    val weatherSummary: String? = null,
    val isWeatherStale: Boolean = false,
    val forecastEditSummary: String? = null,
    val waypoints: List<WaypointMapMarker> = emptyList()
)
