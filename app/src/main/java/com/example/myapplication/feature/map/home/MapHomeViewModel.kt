package com.example.myapplication.feature.map.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.data.weather.WeatherRepository
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.domain.sync.RouteSyncPendingResolver
import com.example.myapplication.domain.weather.RouteWeatherSummary
import com.example.myapplication.domain.weather.RouteWeatherSummaryBuilder
import com.example.myapplication.feature.routes.RouteListItem
import com.example.myapplication.feature.routes.WaypointMapMarker
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MapHomeViewModel(
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val getRoutesWithWaypointCount: GetRoutesWithWaypointCountUseCase = AppContainer.getRoutesWithWaypointCountUseCase,
    private val weatherRepository: WeatherRepository = AppContainer.weatherRepository,
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<MapHomeUiState>(MapHomeUiState.Loading)
    val uiState: StateFlow<MapHomeUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var preferredRouteId: String? = null

    init {
        loadHome()
    }

    fun loadHome(
        selectedRouteId: String? = null,
        focusedWaypointId: String? = null,
        createdRouteId: String? = null,
        infoMessage: String? = null
    ) {
        selectedRouteId?.let { routeId ->
            preferredRouteId = routeId
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val previousState = _uiState.value
            val previousContent = previousState as? MapHomeUiState.Content
            if (previousState !is MapHomeUiState.Content && previousState !is MapHomeUiState.Empty) {
                _uiState.value = MapHomeUiState.Loading
            }
            val currentUser = authRepository.currentUser.value
            val userId = currentUser?.id
            val lastSyncTimestamp = currentUser?.lastSyncTimestamp
            if (userId == null) {
                _uiState.value = MapHomeUiState.Error("Сессия не найдена. Войдите снова.")
                return@launch
            }

            runCatching { getRoutesWithWaypointCount(userId) }
                .onSuccess { routesWithCounts ->
                    val routeDrafts = coroutineScope {
                        routesWithCounts.map { item ->
                            async {
                                val weatherState = loadWeatherSummary(
                                    routeId = item.route.id,
                                    waypointCount = item.waypointCount
                                )
                                RouteItemDraft(
                                    item = RouteListItem(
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
                                        isWeatherStale = weatherState.summary.isStale,
                                        waypoints = emptyList()
                                    ),
                                    bundles = weatherState.bundles
                                )
                            }
                        }.map { deferred -> deferred.await() }
                    }
                    val routeItemsWithoutMarkers = routeDrafts.map(RouteItemDraft::item)

                    if (routeItemsWithoutMarkers.isEmpty()) {
                        preferredRouteId = null
                        _uiState.value = MapHomeUiState.Empty(
                            userEmail = GuestSession.displayEmail(currentUser),
                            createdRouteId = createdRouteId,
                            infoMessage = infoMessage
                        )
                        return@onSuccess
                    }

                    val targetRouteId = selectedRouteId
                        ?: preferredRouteId
                        ?: previousContent?.selectedRouteId
                        ?: createdRouteId
                        ?: routeItemsWithoutMarkers.first().route.id

                    val exists = routeItemsWithoutMarkers.any { item -> item.route.id == targetRouteId }
                    val resolvedRouteId = if (exists) targetRouteId else routeItemsWithoutMarkers.first().route.id
                    val selectedDraft = routeDrafts.firstOrNull { draft ->
                        draft.item.route.id == resolvedRouteId
                    } ?: routeDrafts.first()
                    val selectedMarkers = loadWaypointMarkers(
                        routeId = selectedDraft.item.route.id,
                        bundles = selectedDraft.bundles
                    )
                    val routeItems = routeItemsWithoutMarkers.map { item ->
                        if (item.route.id == selectedDraft.item.route.id) {
                            item.copy(waypoints = selectedMarkers)
                        } else {
                            item
                        }
                    }

                    val requestedFocusedWaypointId = focusedWaypointId
                        ?: previousContent?.focusedWaypointId?.takeIf {
                            selectedRouteId == null && createdRouteId == null
                        }
                    val selectedRoute = routeItems.firstOrNull { item ->
                        item.route.id == resolvedRouteId
                    } ?: routeItems.first()
                    preferredRouteId = selectedRoute.route.id
                    val hasFocusedWaypoint = selectedRoute.waypoints.any { waypoint ->
                        waypoint.id == requestedFocusedWaypointId
                    }
                    val resolvedInfoMessage = when {
                        requestedFocusedWaypointId != null && hasFocusedWaypoint -> infoMessage
                        requestedFocusedWaypointId != null -> "Выбранная точка не найдена на маршруте."
                        else -> infoMessage
                    }

                    _uiState.value = MapHomeUiState.Content(
                        userEmail = GuestSession.displayEmail(currentUser),
                        routes = routeItems,
                        selectedRouteId = selectedRoute.route.id,
                        focusedWaypointId = requestedFocusedWaypointId?.takeIf { hasFocusedWaypoint },
                        createdRouteId = createdRouteId,
                        infoMessage = resolvedInfoMessage
                    )
                }
                .onFailure { error ->
                    _uiState.value = MapHomeUiState.Error(
                        error.message ?: "Не удалось загрузить главный экран"
                    )
                }
        }
    }

    fun selectRoute(routeId: String) {
        val state = _uiState.value as? MapHomeUiState.Content ?: return
        if (state.selectedRouteId == routeId) return
        loadHome(selectedRouteId = routeId)
    }

    fun clearWaypointFocus() {
        val state = _uiState.value as? MapHomeUiState.Content ?: return
        if (state.focusedWaypointId == null) return
        _uiState.value = state.copy(
            focusedWaypointId = null,
            infoMessage = null
        )
    }

    fun createRoute() {
        val currentState = _uiState.value
        val currentUser = authRepository.currentUser.value
        val userId = currentUser?.id
        if (userId == null) {
            _uiState.value = MapHomeUiState.Error("Сессия не найдена. Войдите снова.")
            return
        }

        markCreating(true)

        val currentCount = when (currentState) {
            is MapHomeUiState.Content -> currentState.routes.size
            else -> 0
        }
        val routeName = "Новый маршрут ${currentCount + 1}"

        viewModelScope.launch {
            runCatching {
                routesRepository.createRoute(
                    userId = userId,
                    routeName = routeName
                )
            }.onSuccess { route ->
                loadHome(
                    selectedRouteId = route.id,
                    focusedWaypointId = null,
                    createdRouteId = route.id,
                    infoMessage = "Маршрут создан: ${route.routeName}"
                )
            }.onFailure { error ->
                markCreating(false)
                _uiState.value = MapHomeUiState.Error(
                    error.message ?: "Не удалось создать маршрут"
                )
            }
        }
    }

    fun onCreatedRouteNavigationHandled() {
        val state = _uiState.value
        _uiState.value = when (state) {
            is MapHomeUiState.Content -> state.copy(createdRouteId = null)
            is MapHomeUiState.Empty -> state.copy(createdRouteId = null)
            else -> state
        }
    }

    private fun markCreating(isCreating: Boolean) {
        val state = _uiState.value
        _uiState.value = when (state) {
            is MapHomeUiState.Content -> state.copy(isCreatingRoute = isCreating)
            is MapHomeUiState.Empty -> state.copy(isCreatingRoute = isCreating)
            else -> state
        }
    }

    private suspend fun loadWeatherSummary(
        routeId: String,
        waypointCount: Int
    ): LoadedRouteWeather {
        if (waypointCount == 0) {
            return LoadedRouteWeather(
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
            LoadedRouteWeather(
                summary = RouteWeatherSummaryBuilder.fromBundles(bundles),
                bundles = bundles
            )
        }.getOrElse { error ->
            LoadedRouteWeather(
                summary = RouteWeatherSummary(
                    status = null,
                    isStale = true,
                    summaryText = error.message ?: "Не удалось загрузить сводку прогноза"
                ),
                bundles = emptyList()
            )
        }
    }

    private suspend fun loadWaypointMarkers(
        routeId: String,
        bundles: List<com.example.myapplication.model.WaypointForecastBundle>
    ): List<WaypointMapMarker> {
        val bundlesByWaypointId = bundles.associateBy { bundle -> bundle.waypointId }
        return runCatching {
            waypointsRepository.getWaypoints(routeId).map { waypoint ->
                val bundle = bundlesByWaypointId[waypoint.id]
                WaypointMapMarker(
                    id = waypoint.id,
                    latitude = waypoint.latitude,
                    longitude = waypoint.longitude,
                    title = waypoint.pointName,
                    status = bundle?.aggregatedForecast?.conditionStatus
                )
            }
        }.getOrElse {
            emptyList()
        }
    }

    private data class RouteItemDraft(
        val item: RouteListItem,
        val bundles: List<com.example.myapplication.model.WaypointForecastBundle>
    )

    private data class LoadedRouteWeather(
        val summary: RouteWeatherSummary,
        val bundles: List<com.example.myapplication.model.WaypointForecastBundle>
    )
}
