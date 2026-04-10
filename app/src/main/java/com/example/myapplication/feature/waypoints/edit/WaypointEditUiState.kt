package com.example.myapplication.feature.waypoints.edit

data class WaypointEditUiState(
    val isLoading: Boolean = true,
    val pointName: String = "",
    val estimatedArrivalText: String = "",
    val latitudeText: String = "",
    val longitudeText: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSaved: Boolean = false
)
