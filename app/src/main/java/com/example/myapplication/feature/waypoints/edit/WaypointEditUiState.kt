package com.example.myapplication.feature.waypoints.edit

import com.example.myapplication.model.GeoPoint

data class WaypointEditUiState(
    val isCreateMode: Boolean = false,
    val isLoading: Boolean = true,
    val screenTitle: String = "Редактирование точки",
    val orderIndex: Int = 0,
    val pointName: String = "",
    val pointNameError: String? = null,
    val estimatedArrivalText: String = "",
    val estimatedArrivalError: String? = null,
    val latitudeText: String = "",
    val latitudeError: String? = null,
    val longitudeText: String = "",
    val longitudeError: String? = null,
    val routeGeometry: List<GeoPoint> = emptyList(),
    val referencePoints: List<GeoPoint> = emptyList(),
    val etaFormatHint: String = "Формат: дд.мм.гггг чч:мм",
    val etaForecastHint: String? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isSaved: Boolean = false
)
