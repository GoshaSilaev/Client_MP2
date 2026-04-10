package com.example.myapplication.feature.route.details

import com.example.myapplication.model.Route
import com.example.myapplication.model.Waypoint

sealed interface RouteDetailsUiState {
    data object Loading : RouteDetailsUiState
    data class Content(
        val route: Route,
        val waypoints: List<Waypoint>,
        val isMockRequestInProgress: Boolean = false,
        val infoMessage: String? = null
    ) : RouteDetailsUiState

    data class Error(val message: String) : RouteDetailsUiState
}
