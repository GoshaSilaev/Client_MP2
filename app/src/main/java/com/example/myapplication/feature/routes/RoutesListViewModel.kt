package com.example.myapplication.feature.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.domain.usecase.GetRouteWeatherSummaryUseCase
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.domain.sync.RouteSyncPendingResolver
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RoutesListViewModel(
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val settingsRepository: SettingsRepository = AppContainer.settingsRepository,
    private val getRoutesWithWaypointCount: GetRoutesWithWaypointCountUseCase = AppContainer.getRoutesWithWaypointCountUseCase,
    private val getRouteWeatherSummary: GetRouteWeatherSummaryUseCase = AppContainer.getRouteWeatherSummaryUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<RoutesUiState>(RoutesUiState.Loading)
    val uiState: StateFlow<RoutesUiState> = _uiState.asStateFlow()

    fun loadRoutes() {
        viewModelScope.launch {
            loadRoutesInternal()
        }
    }

    fun showExamples() {
        viewModelScope.launch {
            runCatching { settingsRepository.setDemoDataEnabled(true) }
                .onFailure { error ->
                    _uiState.value = RoutesUiState.Error(
                        error.toUserMessage("Не удалось добавить примеры")
                    )
                    return@launch
                }
            loadRoutesInternal()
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
                    error.toUserMessage("Не удалось создать маршрут")
                )
                return@launch
            }

            loadRoutesInternal()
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
                        error.toUserMessage("Не удалось удалить маршрут")
                    )
                    return@launch
                }

            loadRoutesInternal()
        }
    }

    private suspend fun loadRoutesInternal() {
        _uiState.value = RoutesUiState.Loading
        val currentUser = authRepository.currentUser.value
        val userId = currentUser?.id
        val lastSyncTimestamp = currentUser?.lastSyncTimestamp
        if (userId == null) {
            _uiState.value = RoutesUiState.Error("Сессия не найдена. Войдите снова.")
            return
        }

        runCatching { getRoutesWithWaypointCount(userId) }
            .onSuccess { routesWithCounts ->
                val routeItems = coroutineScope {
                    routesWithCounts.map { item ->
                        async {
                            val weatherState = getRouteWeatherSummary(
                                routeId = item.route.id,
                                waypointCount = item.waypointCount
                            )
                            RouteListItem(
                                route = item.route,
                                waypointCount = item.waypointCount,
                                isPendingSync = !GuestSession.isGuest(currentUser) &&
                                    RouteSyncPendingResolver.isPendingSync(
                                        lastSyncTimestamp = lastSyncTimestamp,
                                        routeUpdatedAt = item.route.updatedAt,
                                        bundles = weatherState.bundles
                                    ),
                                weatherStatus = weatherState.summary.status,
                                weatherSummary = weatherState.summary.summaryText,
                                isWeatherStale = weatherState.summary.isStale
                            )
                        }
                    }.map { deferred -> deferred.await() }
                }

                _uiState.value = if (routeItems.isEmpty()) {
                    RoutesUiState.Empty
                } else {
                    RoutesUiState.Content(routeItems)
                }
            }
            .onFailure { error ->
                _uiState.value = RoutesUiState.Error(
                    error.toUserMessage("Не удалось загрузить маршруты")
                )
            }
    }

}
