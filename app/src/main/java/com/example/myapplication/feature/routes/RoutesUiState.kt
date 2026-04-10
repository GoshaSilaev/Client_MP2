package com.example.myapplication.feature.routes

import com.example.myapplication.model.Route

sealed interface RoutesUiState {
    data object Loading : RoutesUiState
    data class Content(val routes: List<Route>) : RoutesUiState
    data object Empty : RoutesUiState
    data class Error(val message: String) : RoutesUiState
}
