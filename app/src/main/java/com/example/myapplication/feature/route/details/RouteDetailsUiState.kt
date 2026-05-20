package com.example.myapplication.feature.route.details

import com.example.myapplication.model.Route
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WeatherConditionStatus

sealed interface RouteDetailsUiState {
    data object Loading : RouteDetailsUiState
    data class Content(
        val route: Route,
        val waypoints: List<Waypoint>,
        val weatherStatus: WeatherConditionStatus? = null,
        val weatherSummary: String? = null,
        val isWeatherStale: Boolean = false,
        val forecastEditSummary: String? = null,
        val forecastEditedWaypointIds: Set<String> = emptySet(),
        val waypointStatuses: Map<String, WeatherConditionStatus?> = emptyMap(),
        val isForecastRequestInProgress: Boolean = false,
        val needsMapHomeRefresh: Boolean = false,
        val infoMessage: String? = null
    ) : RouteDetailsUiState

    data class Error(val message: String) : RouteDetailsUiState
}
