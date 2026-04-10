package com.example.myapplication.feature.waypoints.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WaypointsListViewModel(
    private val routeId: String
) : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val routesRepository = AppContainer.routesRepository
    private val waypointsRepository = AppContainer.waypointsRepository

    private val _uiState = MutableStateFlow<WaypointsListUiState>(WaypointsListUiState.Loading)
    val uiState: StateFlow<WaypointsListUiState> = _uiState.asStateFlow()

    fun loadWaypoints() {
        viewModelScope.launch {
            _uiState.value = WaypointsListUiState.Loading
            val userId = authRepository.currentUser.value?.id
            if (userId == null) {
                _uiState.value = WaypointsListUiState.Error("Сессия не найдена. Войдите снова.")
                return@launch
            }

            runCatching {
                val route = routesRepository.getRouteById(userId, routeId)
                if (route == null) {
                    throw IllegalStateException("Маршрут не найден")
                }
                val waypoints = waypointsRepository.getWaypoints(routeId)
                route to waypoints
            }.onSuccess { (route, waypoints) ->
                _uiState.value = if (waypoints.isEmpty()) {
                    WaypointsListUiState.Empty(route.id, route.routeName)
                } else {
                    WaypointsListUiState.Content(route.id, route.routeName, waypoints)
                }
            }.onFailure { error ->
                _uiState.value = WaypointsListUiState.Error(
                    error.message ?: "Не удалось загрузить ключевые точки"
                )
            }
        }
    }

    fun addWaypoint() {
        viewModelScope.launch {
            runCatching {
                waypointsRepository.createWaypoint(routeId = routeId)
            }.onFailure { error ->
                _uiState.value = WaypointsListUiState.Error(
                    error.message ?: "Не удалось добавить точку"
                )
                return@launch
            }
            loadWaypoints()
        }
    }

    fun deleteWaypoint(waypointId: String) {
        viewModelScope.launch {
            runCatching {
                waypointsRepository.deleteWaypoint(routeId, waypointId)
            }.onFailure { error ->
                _uiState.value = WaypointsListUiState.Error(
                    error.message ?: "Не удалось удалить точку"
                )
                return@launch
            }
            loadWaypoints()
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
