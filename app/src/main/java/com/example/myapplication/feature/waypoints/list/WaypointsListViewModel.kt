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

    fun loadWaypoints(
        selectedWaypointId: String? = null,
        focusSelection: Boolean? = null
    ) {
        viewModelScope.launch {
            loadWaypointsInternal(
                selectedWaypointId = selectedWaypointId,
                focusSelection = focusSelection
            )
        }
    }

    fun selectWaypoint(waypointId: String) {
        val state = _uiState.value as? WaypointsListUiState.Content ?: return
        _uiState.value = state.copy(
            selectedWaypointId = waypointId,
            isFocusedOnSelection = true
        )
    }

    fun focusSelectedWaypoint() {
        val state = _uiState.value as? WaypointsListUiState.Content ?: return
        if (state.selectedWaypointId == null) return
        if (state.isFocusedOnSelection) return
        _uiState.value = state.copy(isFocusedOnSelection = true)
    }

    fun showRouteOverview() {
        val state = _uiState.value as? WaypointsListUiState.Content ?: return
        if (!state.isFocusedOnSelection) return
        _uiState.value = state.copy(isFocusedOnSelection = false)
    }

    fun moveWaypointUp(waypointId: String) {
        moveWaypoint(waypointId = waypointId, offset = -1)
    }

    fun moveWaypointDown(waypointId: String) {
        moveWaypoint(waypointId = waypointId, offset = 1)
    }

    fun deleteWaypoint(waypointId: String) {
        val previouslySelected = (_uiState.value as? WaypointsListUiState.Content)?.selectedWaypointId
        viewModelScope.launch {
            runCatching {
                waypointsRepository.deleteWaypoint(routeId, waypointId)
            }.onFailure { error ->
                _uiState.value = WaypointsListUiState.Error(
                    error.toUserMessage("Не удалось удалить остановку")
                )
                return@launch
            }
            needsMapHomeRefresh = true
            val nextSelected = if (previouslySelected == waypointId) null else previouslySelected
            loadWaypointsInternal(selectedWaypointId = nextSelected)
        }
    }

    private fun moveWaypoint(waypointId: String, offset: Int) {
        val state = _uiState.value as? WaypointsListUiState.Content ?: return
        val currentIndex = state.waypoints.indexOfFirst { item -> item.waypoint.id == waypointId }
        if (currentIndex < 0) return

        val targetIndex = currentIndex + offset
        if (targetIndex !in state.waypoints.indices) return

        viewModelScope.launch {
            runCatching {
                waypointsRepository.moveWaypoint(
                    routeId = routeId,
                    waypointId = waypointId,
                    newIndex = targetIndex
                )
            }.onFailure { error ->
                _uiState.value = WaypointsListUiState.Error(
                    error.toUserMessage("Не удалось изменить порядок остановок")
                )
                return@launch
            }
            needsMapHomeRefresh = true
            loadWaypointsInternal(selectedWaypointId = waypointId, focusSelection = true)
        }
    }

    private suspend fun loadWaypointsInternal(
        selectedWaypointId: String? = null,
        focusSelection: Boolean? = null
    ) {
        val previousContent = _uiState.value as? WaypointsListUiState.Content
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

            val targetId = selectedWaypointId ?: items.first().waypoint.id
            val hasTarget = items.any { it.waypoint.id == targetId }
            val preservedFocus = focusSelection
                ?: previousContent?.isFocusedOnSelection
                ?: false
            _uiState.value = WaypointsListUiState.Content(
                routeId = route.id,
                routeName = route.routeName,
                routeGeometry = route.geometry,
                waypoints = items,
                selectedWaypointId = if (hasTarget) targetId else items.first().waypoint.id,
                isFocusedOnSelection = hasTarget && preservedFocus,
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
