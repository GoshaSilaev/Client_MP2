package com.example.myapplication.feature.weather.route

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.model.WaypointForecastBundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RouteForecastViewModel(
    private val routeId: String
) : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val routesRepository = AppContainer.routesRepository
    private val waypointsRepository = AppContainer.waypointsRepository
    private val weatherRepository = AppContainer.weatherRepository
    private val settingsRepository = AppContainer.settingsRepository

    private val _uiState = MutableStateFlow<RouteForecastUiState>(RouteForecastUiState.Loading)
    val uiState: StateFlow<RouteForecastUiState> = _uiState.asStateFlow()

    init {
        loadForecast()
    }

    fun loadForecast() {
        viewModelScope.launch {
            _uiState.value = RouteForecastUiState.Loading
            val userId = authRepository.currentUser.value?.id
            if (userId == null) {
                _uiState.value = RouteForecastUiState.Error("Сессия не найдена. Войдите снова.")
                return@launch
            }

            runCatching {
                val route = routesRepository.getRouteById(userId, routeId)
                    ?: throw IllegalStateException("Маршрут не найден")
                val waypoints = waypointsRepository.getWaypoints(routeId)
                val bundles = weatherRepository.getForecastBundlesByRouteId(routeId)
                Triple(
                    route.routeName,
                    buildItems(waypoints, bundles),
                    settingsRepository.getSettings().useImperialUnits
                )
            }.onSuccess { (routeName, items, useImperialUnits) ->
                _uiState.value = if (items.isEmpty()) {
                    RouteForecastUiState.Empty(routeId = routeId, routeName = routeName)
                } else {
                    RouteForecastUiState.Content(
                        routeId = routeId,
                        routeName = routeName,
                        items = items,
                        useImperialUnits = useImperialUnits,
                        infoMessage = if (items.any { it.aggregatedForecast == null }) {
                            "Часть точек без агрегированного прогноза"
                        } else {
                            null
                        }
                    )
                }
            }.onFailure { error ->
                _uiState.value = RouteForecastUiState.Error(
                    error.message ?: "Не удалось загрузить прогноз по маршруту"
                )
            }
        }
    }

    fun refreshForecast() {
        val current = _uiState.value as? RouteForecastUiState.Content ?: return
        viewModelScope.launch {
            _uiState.value = current.copy(
                isRefreshing = true,
                infoMessage = null
            )
            runCatching {
                val bundles = weatherRepository.refreshForecastByRouteId(routeId)
                val waypoints = waypointsRepository.getWaypoints(routeId)
                buildItems(waypoints, bundles) to settingsRepository.getSettings().useImperialUnits
            }.onSuccess { (items, useImperialUnits) ->
                _uiState.value = current.copy(
                    items = items,
                    useImperialUnits = useImperialUnits,
                    isRefreshing = false,
                    infoMessage = if (items.any { it.aggregatedForecast == null }) {
                        "Прогноз обновлен, но часть точек без результата"
                    } else {
                        "Прогноз обновлен"
                    },
                    errorMessage = null
                )
            }.onFailure { error ->
                _uiState.value = current.copy(
                    isRefreshing = false,
                    errorMessage = error.message ?: "Не удалось обновить прогноз"
                )
            }
        }
    }

    private fun buildItems(
        waypoints: List<com.example.myapplication.model.Waypoint>,
        bundles: List<WaypointForecastBundle>
    ): List<RouteForecastItem> {
        val bundlesByWaypointId = bundles.associateBy { bundle -> bundle.waypointId }
        return waypoints.map { waypoint ->
            val bundle = bundlesByWaypointId[waypoint.id]
            RouteForecastItem(
                waypointId = waypoint.id,
                pointName = waypoint.pointName,
                estimatedArrivalTime = waypoint.estimatedArrivalTime,
                sourceCount = bundle?.sourceForecasts?.size ?: 0,
                aggregatedForecast = bundle?.aggregatedForecast
            )
        }
    }

    companion object {
        fun factory(routeId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RouteForecastViewModel(routeId = routeId) as T
                }
            }
        }
    }
}
