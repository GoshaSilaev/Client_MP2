package com.example.myapplication.feature.waypoints.list

import com.example.myapplication.model.Waypoint

sealed interface WaypointsListUiState {
    data object Loading : WaypointsListUiState
    data class Content(
        val routeId: String,
        val routeName: String,
        val waypoints: List<Waypoint>
    ) : WaypointsListUiState

    data class Empty(
        val routeId: String,
        val routeName: String
    ) : WaypointsListUiState

    data class Error(val message: String) : WaypointsListUiState
}
