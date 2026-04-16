package com.example.myapplication.feature.map.home

import com.example.myapplication.feature.routes.RouteListItem

sealed interface MapHomeUiState {
    data object Loading : MapHomeUiState
    data class Error(val message: String) : MapHomeUiState
    data class Empty(
        val userEmail: String,
        val isCreatingRoute: Boolean = false,
        val createdRouteId: String? = null,
        val infoMessage: String? = null
    ) : MapHomeUiState

    data class Content(
        val userEmail: String,
        val routes: List<RouteListItem>,
        val selectedRouteId: String,
        val focusedWaypointId: String? = null,
        val isCreatingRoute: Boolean = false,
        val createdRouteId: String? = null,
        val infoMessage: String? = null
    ) : MapHomeUiState
}
