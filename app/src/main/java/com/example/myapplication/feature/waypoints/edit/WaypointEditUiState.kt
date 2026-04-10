package com.example.myapplication.feature.waypoints.edit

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
    val etaFormatHint: String = "Формат: дд.мм.гггг чч:мм",
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isSaved: Boolean = false
)
