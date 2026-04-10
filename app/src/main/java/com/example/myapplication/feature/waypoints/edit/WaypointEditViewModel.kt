package com.example.myapplication.feature.waypoints.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.model.Waypoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WaypointEditViewModel(
    private val routeId: String,
    private val waypointId: String
) : ViewModel() {

    private val waypointsRepository = AppContainer.waypointsRepository

    private var loadedWaypoint: Waypoint? = null

    private val _uiState = MutableStateFlow(WaypointEditUiState())
    val uiState: StateFlow<WaypointEditUiState> = _uiState.asStateFlow()

    init {
        loadWaypoint()
    }

    fun loadWaypoint() {
        viewModelScope.launch {
            _uiState.value = WaypointEditUiState(isLoading = true)
            runCatching {
                waypointsRepository.getWaypointById(routeId, waypointId)
            }.onSuccess { waypoint ->
                if (waypoint == null) {
                    _uiState.value = WaypointEditUiState(
                        isLoading = false,
                        errorMessage = "Точка не найдена"
                    )
                    return@onSuccess
                }
                loadedWaypoint = waypoint
                _uiState.value = WaypointEditUiState(
                    isLoading = false,
                    pointName = waypoint.pointName,
                    estimatedArrivalText = waypoint.estimatedArrivalTime?.toString().orEmpty(),
                    latitudeText = waypoint.latitude.toString(),
                    longitudeText = waypoint.longitude.toString()
                )
            }.onFailure { error ->
                _uiState.value = WaypointEditUiState(
                    isLoading = false,
                    errorMessage = error.message ?: "Ошибка загрузки точки"
                )
            }
        }
    }

    fun onPointNameChange(value: String) {
        _uiState.value = _uiState.value.copy(pointName = value, errorMessage = null)
    }

    fun onEstimatedArrivalChange(value: String) {
        _uiState.value = _uiState.value.copy(estimatedArrivalText = value, errorMessage = null)
    }

    fun onLatitudeChange(value: String) {
        _uiState.value = _uiState.value.copy(latitudeText = value, errorMessage = null)
    }

    fun onLongitudeChange(value: String) {
        _uiState.value = _uiState.value.copy(longitudeText = value, errorMessage = null)
    }

    fun save() {
        val state = _uiState.value
        val source = loadedWaypoint ?: return

        if (state.pointName.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Название точки обязательно")
            return
        }

        val latitude = state.latitudeText.toDoubleOrNull()
        val longitude = state.longitudeText.toDoubleOrNull()
        if (latitude == null || longitude == null) {
            _uiState.value = state.copy(errorMessage = "Координаты должны быть числами")
            return
        }

        val eta = state.estimatedArrivalText.trim().let { value ->
            if (value.isEmpty()) return@let null
            value.toLongOrNull()
        }
        if (state.estimatedArrivalText.isNotBlank() && eta == null) {
            _uiState.value = state.copy(errorMessage = "Время должно быть epoch millis")
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(
                isSaving = true,
                errorMessage = null,
                isSaved = false
            )
            runCatching {
                val updated = source.copy(
                    pointName = state.pointName.trim(),
                    latitude = latitude,
                    longitude = longitude,
                    estimatedArrivalTime = eta
                )
                waypointsRepository.updateWaypoint(updated)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    isSaved = true
                )
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = error.message ?: "Ошибка сохранения"
                )
            }
        }
    }

    fun onSavedHandled() {
        _uiState.value = _uiState.value.copy(isSaved = false)
    }

    companion object {
        fun factory(routeId: String, waypointId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WaypointEditViewModel(routeId, waypointId) as T
                }
            }
        }
    }
}
