package com.example.myapplication.feature.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RoutesListViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val routesRepository = AppContainer.routesRepository
    private val getRoutesWithWaypointCount = AppContainer.getRoutesWithWaypointCountUseCase

    private val _uiState = MutableStateFlow<RoutesUiState>(RoutesUiState.Loading)
    val uiState: StateFlow<RoutesUiState> = _uiState.asStateFlow()

    fun loadRoutes() {
        viewModelScope.launch {
            _uiState.value = RoutesUiState.Loading
            val userId = authRepository.currentUser.value?.id
            val lastSyncTimestamp = authRepository.currentUser.value?.lastSyncTimestamp
            if (userId == null) {
                _uiState.value = RoutesUiState.Error("Сессия не найдена. Войдите снова.")
                return@launch
            }

            runCatching { getRoutesWithWaypointCount(userId) }
                .onSuccess { routesWithCounts ->
                    val routeItems = routesWithCounts.map { item ->
                        RouteListItem(
                            route = item.route,
                            waypointCount = item.waypointCount,
                            isPendingSync = lastSyncTimestamp == null ||
                                item.route.updatedAt > lastSyncTimestamp
                        )
                    }

                    _uiState.value = if (routeItems.isEmpty()) {
                        RoutesUiState.Empty
                    } else {
                        RoutesUiState.Content(routeItems)
                    }
                }
                .onFailure { error ->
                    _uiState.value = RoutesUiState.Error(
                        error.message ?: "Не удалось загрузить маршруты"
                    )
                }
        }
    }

    fun createRoute() {
        viewModelScope.launch {
            val userId = authRepository.currentUser.value?.id
            if (userId == null) {
                _uiState.value = RoutesUiState.Error("Сессия не найдена. Войдите снова.")
                return@launch
            }

            val currentRoutesCount = when (val state = _uiState.value) {
                is RoutesUiState.Content -> state.routes.size
                else -> 0
            }
            val nextName = "Новый маршрут ${currentRoutesCount + 1}"

            runCatching {
                routesRepository.createRoute(
                    userId = userId,
                    routeName = nextName
                )
            }.onFailure { error ->
                _uiState.value = RoutesUiState.Error(
                    error.message ?: "Не удалось создать маршрут"
                )
                return@launch
            }

            loadRoutes()
        }
    }

    fun deleteRoute(routeId: String) {
        viewModelScope.launch {
            val userId = authRepository.currentUser.value?.id
            if (userId == null) {
                _uiState.value = RoutesUiState.Error("Сессия не найдена. Войдите снова.")
                return@launch
            }

            runCatching { routesRepository.deleteRoute(userId, routeId) }
                .onFailure { error ->
                    _uiState.value = RoutesUiState.Error(
                        error.message ?: "Не удалось удалить маршрут"
                    )
                    return@launch
                }

            loadRoutes()
        }
    }
}
