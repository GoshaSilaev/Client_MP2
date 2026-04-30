package com.example.myapplication.feature.waypoints.list

import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.Waypoint

data class WaypointListItem(
    val waypoint: Waypoint,
    val quickStatus: WeatherConditionStatus?,
    val statusErrorMessage: String? = null
)

sealed interface WaypointsListUiState {
    data object Loading : WaypointsListUiState
    data class Content(
        val routeId: String,
        val routeName: String,
        val routeGeometry: List<GeoPoint>,
        val waypoints: List<WaypointListItem>,
        val selectedWaypointId: String? = null,
        val isFocusedOnSelection: Boolean = false,
        val needsMapHomeRefresh: Boolean = false
    ) : WaypointsListUiState

    data class Empty(
        val routeId: String,
        val routeName: String,
        val routeGeometry: List<GeoPoint>,
        val needsMapHomeRefresh: Boolean = false
    ) : WaypointsListUiState

    data class Error(val message: String) : WaypointsListUiState
}
