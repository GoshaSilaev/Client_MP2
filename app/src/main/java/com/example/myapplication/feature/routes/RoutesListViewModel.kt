package com.example.myapplication.feature.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.domain.sync.RouteSyncPendingResolver
import com.example.myapplication.domain.weather.RouteWeatherSummary
import com.example.myapplication.domain.weather.RouteWeatherSummaryBuilder
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RoutesListViewModel(
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val getRoutesWithWaypointCount: GetRoutesWithWaypointCountUseCase = AppContainer.getRoutesWithWaypointCountUseCase,
    private val weatherRepository: WeatherRepository = AppContainer.weatherRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<RoutesUiState>(RoutesUiState.Loading)
    val uiState: StateFlow<RoutesUiState> = _uiState.asStateFlow()

    fun loadRoutes() {
        viewModelScope.launch {
            _uiState.value = RoutesUiState.Loading
            val currentUser = authRepository.currentUser.value
            val userId = currentUser?.id
            val lastSyncTimestamp = currentUser?.lastSyncTimestamp
            if (userId == null) {
                _uiState.value = RoutesUiState.Error("Сессия не найдена. Войдите снова.")
                return@launch
            }

            runCatching { getRoutesWithWaypointCount(userId) }
                .onSuccess { routesWithCounts ->
                    val routeItems = coroutineScope {
                        routesWithCounts.map { item ->
                            async {
                                val weatherState = loadWeatherSummary(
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

    private suspend fun loadWeatherSummary(
        routeId: String,
        waypointCount: Int
    ): LoadedRouteWeatherSummary {
        if (waypointCount == 0) {
            return LoadedRouteWeatherSummary(
                summary = RouteWeatherSummary(
                    status = null,
                    isStale = false,
                    summaryText = "Нет ключевых точек"
                ),
                bundles = emptyList()
            )
        }

        return runCatching {
            val bundles = weatherRepository.getForecastBundlesByRouteId(routeId)
            LoadedRouteWeatherSummary(
                summary = RouteWeatherSummaryBuilder.fromBundles(bundles),
                bundles = bundles
            )
        }.getOrElse { error ->
            LoadedRouteWeatherSummary(
                summary = RouteWeatherSummary(
                    status = null,
                    isStale = true,
                    summaryText = error.message ?: "Не удалось загрузить сводку прогноза"
                ),
                bundles = emptyList()
            )
        }
    }

    private data class LoadedRouteWeatherSummary(
        val summary: RouteWeatherSummary,
        val bundles: List<com.example.myapplication.model.WaypointForecastBundle>
    )
}
