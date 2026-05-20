package com.example.myapplication.feature.weather.route

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.weather.hasPartialData
import com.example.myapplication.domain.weather.partialDataExplanation
import com.example.myapplication.domain.weather.WeatherStatusExplainer
import com.example.myapplication.feature.weather.common.forecastEditNotice
import com.example.myapplication.feature.weather.common.forecastEditSummary
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RouteForecastViewModel(
    private val routeId: String,
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository,
    private val weatherRepository: WeatherRepository = AppContainer.weatherRepository
) : ViewModel() {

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
                coroutineScope {
                    val routeDeferred = async {
                        routesRepository.getRouteById(userId, routeId)
                            ?: throw IllegalStateException("Маршрут не найден")
                    }
                    val waypointsDeferred = async { waypointsRepository.getWaypoints(routeId) }
                    val bundlesDeferred = async { weatherRepository.getForecastBundlesByRouteId(routeId) }
                    val route = routeDeferred.await()
                    ForecastScreenData(
                        routeName = route.routeName,
                        routeType = route.routeType,
                        routeUpdatedAt = route.updatedAt,
                        items = buildItems(
                            routeUpdatedAt = route.updatedAt,
                            waypoints = waypointsDeferred.await(),
                            bundles = bundlesDeferred.await()
                        )
                    )
                }
            }.onSuccess { data ->
                _uiState.value = if (data.items.isEmpty()) {
                    RouteForecastUiState.Empty(routeId = routeId, routeName = data.routeName)
                } else {
                    RouteForecastUiState.Content(
                        routeId = routeId,
                        routeName = data.routeName,
                        routeType = data.routeType,
                        routeUpdatedAt = data.routeUpdatedAt,
                        items = data.items,
                        forecastEditSummary = forecastEditSummary(
                            data.items.mapNotNull { item -> item.forecastEditNotice }
                        ),
                        infoMessage = buildInfoMessage(data.items)
                    )
                }
            }.onFailure { error ->
                _uiState.value = RouteForecastUiState.Error(
                    error.toUserMessage("Не удалось загрузить прогноз по маршруту")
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
                buildItems(
                    routeUpdatedAt = current.routeUpdatedAt,
                    waypoints = waypoints,
                    bundles = bundles
                )
            }.onSuccess { items ->
                _uiState.value = current.copy(
                    items = items,
                    forecastEditSummary = forecastEditSummary(
                        items.mapNotNull { item -> item.forecastEditNotice }
                    ),
                    isRefreshing = false,
                    needsMapHomeRefresh = current.needsMapHomeRefresh || items.isNotEmpty(),
                    infoMessage = buildRefreshMessage(items),
                    errorMessage = null
                )
            }.onFailure { error ->
                _uiState.value = current.copy(
                    isRefreshing = false,
                    errorMessage = error.toUserMessage("Не удалось обновить прогноз")
                )
            }
        }
    }

    private fun buildItems(
        routeUpdatedAt: Long,
        waypoints: List<Waypoint>,
        bundles: List<WaypointForecastBundle>
    ): List<RouteForecastItem> {
        val bundlesByWaypointId = bundles.associateBy { bundle -> bundle.waypointId }
        return waypoints.map { waypoint ->
            val bundle = bundlesByWaypointId[waypoint.id]
            val editNotice = forecastEditNotice(
                routeUpdatedAt = routeUpdatedAt,
                waypoint = waypoint,
                bundle = bundle
            )
            RouteForecastItem(
                waypointId = waypoint.id,
                pointName = waypoint.pointName,
                estimatedArrivalTime = waypoint.estimatedArrivalTime,
                estimatedDepartureTime = waypoint.estimatedDepartureTime,
                sourceCount = bundle?.sourceForecasts?.size ?: 0,
                aggregatedForecast = bundle?.aggregatedForecast,
                statusExplanation = bundle?.aggregatedForecast?.statusExplanation
                    ?: bundle?.aggregatedForecast?.let(WeatherStatusExplainer::explain),
                hasPartialData = bundle?.hasPartialData() == true,
                partialDataMessage = bundle?.partialDataExplanation(),
                isStale = bundle?.isStale == true,
                message = bundle?.message,
                forecastEditNotice = editNotice
            )
        }
    }

    private fun buildInfoMessage(items: List<RouteForecastItem>): String? {
        val staleCount = items.count { it.isStale }
        val emptyCount = items.count { it.aggregatedForecast == null }
        val partialCount = items.count { it.hasPartialData }
        return when {
            staleCount > 0 && partialCount > 0 ->
                "Часть остановок показана из последнего сохраненного прогноза, часть данных недоступна"
            staleCount > 0 -> "Часть остановок показана из последнего сохраненного прогноза"
            partialCount > 0 -> "Часть остановок содержит неполный прогноз"
            emptyCount > 0 -> "Часть остановок без прогноза"
            else -> null
        }
    }

    private fun buildRefreshMessage(items: List<RouteForecastItem>): String {
        val staleCount = items.count { it.isStale }
        val emptyCount = items.count { it.aggregatedForecast == null }
        val partialCount = items.count { it.hasPartialData }
        return when {
            staleCount > 0 && partialCount > 0 ->
                "Прогноз обновлен частично. Для части остановок сохранена предыдущая версия, часть данных недоступна."
            staleCount > 0 -> "Прогноз обновлен частично. Для части остановок сохранена предыдущая версия."
            partialCount > 0 -> "Прогноз обновлен, но часть погодных данных недоступна"
            emptyCount > 0 -> "Прогноз обновлен, но часть остановок без результата"
            else -> "Прогноз обновлен"
        }
    }

    private data class ForecastScreenData(
        val routeName: String,
        val routeType: RouteType,
        val routeUpdatedAt: Long,
        val items: List<RouteForecastItem>
    )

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
