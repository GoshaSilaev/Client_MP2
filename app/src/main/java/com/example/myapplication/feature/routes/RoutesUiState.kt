package com.example.myapplication.feature.routes

import com.example.myapplication.model.Route
import com.example.myapplication.model.WeatherConditionStatus

data class WaypointMapMarker(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val status: WeatherConditionStatus?
)

data class RouteListItem(
    val route: Route,
    val waypointCount: Int,
    val isPendingSync: Boolean = false,
    val weatherStatus: WeatherConditionStatus? = null,
    val weatherSummary: String? = null,
    val isWeatherStale: Boolean = false,
    val waypoints: List<WaypointMapMarker> = emptyList()
)

sealed interface RoutesUiState {
    data object Loading : RoutesUiState
    data class Content(val routes: List<RouteListItem>) : RoutesUiState
    data object Empty : RoutesUiState
    data class Error(val message: String) : RoutesUiState
}
