package com.example.myapplication.feature.weather.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeatherDetailsViewModel(
    private val routeId: String,
    private val waypointId: String
) : ViewModel() {

    private val waypointsRepository = AppContainer.waypointsRepository
    private val getWaypointForecastBundle = AppContainer.getWaypointForecastBundleUseCase

    private val _uiState = MutableStateFlow<WeatherDetailsUiState>(WeatherDetailsUiState.Loading)
    val uiState: StateFlow<WeatherDetailsUiState> = _uiState.asStateFlow()

    init {
        loadForecast()
    }

    fun loadForecast() {
        viewModelScope.launch {
            _uiState.value = WeatherDetailsUiState.Loading

            runCatching {
                val waypoint = waypointsRepository.getWaypointById(routeId, waypointId)
                    ?: throw IllegalStateException("Точка не найдена")
                val forecastBundle = getWaypointForecastBundle(waypointId)
                waypoint.pointName to forecastBundle?.aggregatedForecast
            }.onSuccess { (waypointName, forecast) ->
                _uiState.value = if (forecast == null) {
                    WeatherDetailsUiState.Empty(waypointName = waypointName)
                } else {
                    WeatherDetailsUiState.Content(
                        waypointName = waypointName,
                        forecast = forecast
                    )
                }
            }.onFailure { error ->
                _uiState.value = WeatherDetailsUiState.Error(
                    error.message ?: "Не удалось загрузить прогноз"
                )
            }
        }
    }

    companion object {
        fun factory(routeId: String, waypointId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WeatherDetailsViewModel(routeId, waypointId) as T
                }
            }
        }
    }
}
