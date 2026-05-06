package com.example.myapplication.feature.waypoints.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WaypointsListViewModel(
    private val routeId: String,
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository,
    private val weatherRepository: WeatherRepository = AppContainer.weatherRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<WaypointsListUiState>(WaypointsListUiState.Loading)
    val uiState: StateFlow<WaypointsListUiState> = _uiState.asStateFlow()
    private var needsMapHomeRefresh: Boolean = false

    fun loadWaypoints() {
        viewModelScope.launch {
            loadWaypointsInternal()
        }
    }

    fun deleteWaypoint(waypointId: String) {
        viewModelScope.launch {
            runCatching {
                waypointsRepository.deleteWaypoint(routeId, waypointId)
            }.onFailure { error ->
                _uiState.value = WaypointsListUiState.Error(
                    error.toUserMessage("Не удалось снять остановку")
                )
                return@launch
            }
            needsMapHomeRefresh = true
            loadWaypointsInternal()
        }
    }

    private suspend fun loadWaypointsInternal() {
        _uiState.value = WaypointsListUiState.Loading
        val userId = authRepository.currentUser.value?.id
        if (userId == null) {
            _uiState.value = WaypointsListUiState.Error("Сессия не найдена. Войдите снова.")
            return
        }

        runCatching {
            val route = routesRepository.getRouteById(userId, routeId)
                ?: throw IllegalStateException("Маршрут не найден")
            val waypoints = waypointsRepository.getWaypoints(routeId)
            val bundlesResult = runCatching {
                weatherRepository.getForecastBundlesByRouteId(routeId)
                    .associateBy { bundle -> bundle.waypointId }
            }
            val bundlesByWaypointId = bundlesResult.getOrDefault(emptyMap())
            val statusErrorMessage = bundlesResult.exceptionOrNull()
                ?.toUserMessage("Не удалось загрузить быстрый статус прогноза")
            val items = waypoints.map { waypoint ->
                val bundle = bundlesByWaypointId[waypoint.id]
                WaypointListItem(
                    waypoint = waypoint,
                    quickStatus = bundle?.aggregatedForecast?.conditionStatus,
                    statusErrorMessage = statusErrorMessage
                )
            }
            route to items
        }.onSuccess { (route, items) ->
            if (items.isEmpty()) {
                _uiState.value = WaypointsListUiState.Empty(
                    routeId = route.id,
                    routeName = route.routeName,
                    routeGeometry = route.geometry,
                    needsMapHomeRefresh = needsMapHomeRefresh
                )
                return@onSuccess
            }

            _uiState.value = WaypointsListUiState.Content(
                routeId = route.id,
                routeName = route.routeName,
                waypoints = items,
                needsMapHomeRefresh = needsMapHomeRefresh
            )
        }.onFailure { error ->
            _uiState.value = WaypointsListUiState.Error(
                error.toUserMessage("Не удалось загрузить остановки")
            )
        }
    }

    companion object {
        fun factory(routeId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WaypointsListViewModel(routeId = routeId) as T
                }
            }
        }
    }
}
