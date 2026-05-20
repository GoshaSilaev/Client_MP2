package com.example.myapplication.feature.route.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.domain.weather.RouteWeatherSummaryBuilder
import com.example.myapplication.feature.weather.common.ForecastEditNotice
import com.example.myapplication.feature.weather.common.forecastEditNotice
import com.example.myapplication.feature.weather.common.forecastEditSummary
import com.example.myapplication.model.Route
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
                coroutineScope {
                    val routeDeferred = async {
                        routesRepository.getRouteById(userId, routeId)
                            ?: throw IllegalStateException("Маршрут не найден")
                    }
                    val waypointsDeferred = async { waypointsRepository.getWaypoints(routeId) }
                    val bundlesDeferred = async { weatherRepository.getForecastBundlesByRouteId(routeId) }
                    RouteDetailsData(
                        route = routeDeferred.await(),
                        waypoints = waypointsDeferred.await(),
                        bundles = bundlesDeferred.await()
                    )
                }
            }.onSuccess { data ->
                val summary = RouteWeatherSummaryBuilder.fromBundles(data.bundles)
                val editNotices = buildForecastEditNotices(
                    route = data.route,
                    waypoints = data.waypoints,
                    bundles = data.bundles
                )
                _uiState.value = RouteDetailsUiState.Content(
                    route = data.route,
                    waypoints = data.waypoints,
                    weatherStatus = summary.status,
                    weatherSummary = summary.summaryText,
                    isWeatherStale = summary.isStale,
                    forecastEditSummary = forecastEditSummary(editNotices),
                    forecastEditedWaypointIds = editNotices.map { notice -> notice.waypointId }.toSet(),
                    waypointStatuses = buildWaypointStatusMap(data.bundles)
                )
            }
                .onFailure { error ->
                    _uiState.value = RouteDetailsUiState.Error(
                        error.toUserMessage("Не удалось загрузить маршрут")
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
                    val editNotices = buildForecastEditNotices(
                        route = state.route,
                        waypoints = state.waypoints,
                        bundles = bundles
                    )
                    _uiState.value = state.copy(
                        weatherStatus = summary.status,
                        weatherSummary = summary.summaryText,
                        isWeatherStale = summary.isStale,
                        forecastEditSummary = forecastEditSummary(editNotices),
                        forecastEditedWaypointIds = editNotices.map { notice -> notice.waypointId }.toSet(),
                        waypointStatuses = buildWaypointStatusMap(bundles),
                        isForecastRequestInProgress = false,
                        needsMapHomeRefresh = state.needsMapHomeRefresh || bundles.isNotEmpty(),
                        infoMessage = if (bundles.isEmpty()) {
                            "Нет остановок для прогноза"
                        } else if (staleCount > 0) {
                            "Прогноз обновлен частично. Для $staleCount остановок оставлена последняя сохраненная версия."
                        } else {
                            "Прогноз обновлен для ${bundles.size} остановок"
                        }
                    )
                }
                .onFailure { error ->
                    _uiState.value = RouteDetailsUiState.Error(
                        error.toUserMessage("Не удалось обновить прогноз")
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

    private fun buildForecastEditNotices(
        route: Route,
        waypoints: List<Waypoint>,
        bundles: List<WaypointForecastBundle>
    ): List<ForecastEditNotice> {
        val bundlesByWaypointId = bundles.associateBy { bundle -> bundle.waypointId }
        return waypoints.mapNotNull { waypoint ->
            forecastEditNotice(
                routeUpdatedAt = route.updatedAt,
                waypoint = waypoint,
                bundle = bundlesByWaypointId[waypoint.id]
            )
        }
    }

    private data class RouteDetailsData(
        val route: Route,
        val waypoints: List<Waypoint>,
        val bundles: List<WaypointForecastBundle>
    )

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
