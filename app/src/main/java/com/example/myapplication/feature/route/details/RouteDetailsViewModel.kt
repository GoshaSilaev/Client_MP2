package com.example.myapplication.feature.route.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.domain.weather.RouteWeatherSummaryBuilder
import com.example.myapplication.model.WaypointForecastBundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RouteDetailsViewModel(
    private val routeId: String
) : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val routesRepository = AppContainer.routesRepository
    private val waypointsRepository = AppContainer.waypointsRepository
    private val weatherRepository = AppContainer.weatherRepository
    private val refreshRouteForecastUseCase = AppContainer.refreshRouteForecastUseCase

    private val _uiState = MutableStateFlow<RouteDetailsUiState>(RouteDetailsUiState.Loading)
    val uiState: StateFlow<RouteDetailsUiState> = _uiState.asStateFlow()

    fun loadRoute() {
        viewModelScope.launch {
            _uiState.value = RouteDetailsUiState.Loading
            val userId = authRepository.currentUser.value?.id
            if (userId == null) {
                _uiState.value = RouteDetailsUiState.Error("Сессия не найдена. Войдите снова.")
                return@launch
            }

            runCatching {
                val route = routesRepository.getRouteById(userId, routeId)
                if (route == null) {
                    null
                } else {
                    Triple(
                        route,
                        waypointsRepository.getWaypoints(routeId),
                        weatherRepository.getForecastBundlesByRouteId(routeId)
                    )
                }
            }.onSuccess { result ->
                val route = result?.first
                val waypoints = result?.second.orEmpty()
                val bundles = result?.third.orEmpty()
                if (route == null) {
                    _uiState.value = RouteDetailsUiState.Error("Маршрут не найден")
                } else {
                    val summary = RouteWeatherSummaryBuilder.fromBundles(bundles)
                    _uiState.value = RouteDetailsUiState.Content(
                        route = route,
                        waypoints = waypoints,
                        weatherStatus = summary.status,
                        weatherSummary = summary.summaryText,
                        isWeatherStale = summary.isStale,
                        waypointStatuses = buildWaypointStatusMap(bundles)
                    )
                }
            }
                .onFailure { error ->
                    _uiState.value = RouteDetailsUiState.Error(
                        error.message ?: "Не удалось загрузить маршрут"
                    )
                }
        }
    }

    fun requestForecast() {
        val state = _uiState.value as? RouteDetailsUiState.Content ?: return
        viewModelScope.launch {
            _uiState.value = state.copy(
                isForecastRequestInProgress = true,
                infoMessage = null
            )
            runCatching { refreshRouteForecastUseCase(routeId) }
                .onSuccess { bundles ->
                    val staleCount = bundles.count { bundle -> bundle.isStale }
                    val summary = RouteWeatherSummaryBuilder.fromBundles(bundles)
                    _uiState.value = state.copy(
                        weatherStatus = summary.status,
                        weatherSummary = summary.summaryText,
                        isWeatherStale = summary.isStale,
                        waypointStatuses = buildWaypointStatusMap(bundles),
                        isForecastRequestInProgress = false,
                        needsMapHomeRefresh = state.needsMapHomeRefresh || bundles.isNotEmpty(),
                        infoMessage = if (bundles.isEmpty()) {
                            "Нет ключевых точек для запроса прогноза"
                        } else if (staleCount > 0) {
                            "Прогноз обновлен частично. Для $staleCount точек оставлена последняя сохраненная версия."
                        } else {
                            "Прогноз обновлен для ${bundles.size} точек"
                        }
                    )
                }
                .onFailure { error ->
                    _uiState.value = RouteDetailsUiState.Error(
                        error.message ?: "Не удалось обновить прогноз"
                    )
                }
        }
    }

    private fun buildWaypointStatusMap(
        bundles: List<WaypointForecastBundle>
    ): Map<String, com.example.myapplication.model.WeatherConditionStatus?> {
        return bundles.associate { bundle ->
            bundle.waypointId to bundle.aggregatedForecast?.conditionStatus
        }
    }

    companion object {
        fun factory(routeId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RouteDetailsViewModel(routeId = routeId) as T
                }
            }
        }
    }
}
