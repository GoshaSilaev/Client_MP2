package com.example.myapplication.feature.map.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.domain.usecase.GetRouteWeatherSummaryUseCase
import com.example.myapplication.domain.usecase.GetRoutesWithWaypointCountUseCase
import com.example.myapplication.domain.usecase.RouteWithWaypointCount
import com.example.myapplication.domain.sync.RouteSyncPendingResolver
import com.example.myapplication.domain.weather.WeatherStatusExplainer
import com.example.myapplication.feature.routes.RouteListItem
import com.example.myapplication.feature.routes.WaypointMapMarker
import com.example.myapplication.feature.weather.common.forecastEditNotice
import com.example.myapplication.feature.weather.common.forecastEditSummary
import com.example.myapplication.model.UserProfile
import com.example.myapplication.model.WaypointForecastBundle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MapHomeViewModel(
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val settingsRepository: SettingsRepository = AppContainer.settingsRepository,
    private val getRoutesWithWaypointCount: GetRoutesWithWaypointCountUseCase = AppContainer.getRoutesWithWaypointCountUseCase,
    private val getRouteWeatherSummary: GetRouteWeatherSummaryUseCase = AppContainer.getRouteWeatherSummaryUseCase,
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository,
    private val workDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _uiState = MutableStateFlow<MapHomeUiState>(MapHomeUiState.Loading)
    val uiState: StateFlow<MapHomeUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var preferredRouteId: String? = null

    init {
        loadHome()
    }

    fun showExamples() {
        viewModelScope.launch {
            runCatching { settingsRepository.setDemoDataEnabled(true) }
                .onSuccess {
                    loadHome(infoMessage = "Примеры маршрутов добавлены.")
                }
                .onFailure { error ->
                    _uiState.value = MapHomeUiState.Error(
                        error.toUserMessage("Не удалось добавить примеры")
                    )
                }
        }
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

            runCatching {
                val routesWithCounts = withContext(workDispatcher) {
                    getRoutesWithWaypointCount(userId)
                }
                withContext(workDispatcher) {
                    buildRouteDrafts(
                        routesWithCounts = routesWithCounts,
                        currentUser = currentUser,
                        lastSyncTimestamp = lastSyncTimestamp
                    )
                }
            }
                .onSuccess { routeDrafts ->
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
                    val selectedMarkers = withContext(workDispatcher) {
                        loadWaypointMarkers(
                            route = selectedDraft.item.route,
                            bundles = selectedDraft.bundles
                        )
                    }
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
                        requestedFocusedWaypointId != null -> "Выбранная остановка не найдена на маршруте."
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
                        error.toUserMessage("Не удалось загрузить главный экран")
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
                    error.toUserMessage("Не удалось создать маршрут")
                )
            }
        }
    }

    fun deleteRoute(routeId: String) {
        val currentUser = authRepository.currentUser.value
        val userId = currentUser?.id
        if (userId == null) {
            _uiState.value = MapHomeUiState.Error("Сессия не найдена. Войдите снова.")
            return
        }

        viewModelScope.launch {
            runCatching {
                routesRepository.deleteRoute(userId, routeId)
            }.onSuccess {
                if (preferredRouteId == routeId) {
                    preferredRouteId = null
                }
                loadHome(infoMessage = "Маршрут удален.")
            }.onFailure { error ->
                _uiState.value = MapHomeUiState.Error(
                    error.toUserMessage("Не удалось удалить маршрут")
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

    private suspend fun buildRouteDrafts(
        routesWithCounts: List<RouteWithWaypointCount>,
        currentUser: UserProfile,
        lastSyncTimestamp: Long?
    ): List<RouteItemDraft> {
        return coroutineScope {
            routesWithCounts.map { item ->
                async {
                    val weatherState = getRouteWeatherSummary(
                        routeId = item.route.id,
                        waypointCount = item.waypointCount
                    )
                    val forecastEditSummary = buildForecastEditSummary(
                        routeId = item.route.id,
                        routeType = item.route.routeType,
                        bundles = weatherState.bundles
                    )
                    RouteItemDraft(
                        item = RouteListItem(
                            route = item.route,
                            waypointCount = item.waypointCount,
                            isPendingSync = !GuestSession.isGuest(currentUser) &&
                                RouteSyncPendingResolver.isPendingSync(
                                    lastSyncTimestamp = lastSyncTimestamp,
                                    routeUpdatedAt = item.route.updatedAt
                                ),
                            weatherStatus = weatherState.summary.status,
                            weatherSummary = weatherState.summary.summaryText,
                            isWeatherStale = weatherState.summary.isStale,
                            forecastEditSummary = forecastEditSummary,
                            waypoints = emptyList()
                        ),
                        bundles = weatherState.bundles
                    )
                }
            }.map { deferred -> deferred.await() }
        }
    }

    private suspend fun loadWaypointMarkers(
        route: com.example.myapplication.model.Route,
        bundles: List<WaypointForecastBundle>
    ): List<WaypointMapMarker> {
        val bundlesByWaypointId = bundles.associateBy { bundle -> bundle.waypointId }
        return runCatching {
            waypointsRepository.getWaypoints(route.id).map { waypoint ->
                val bundle = bundlesByWaypointId[waypoint.id]
                val aggregatedForecast = bundle?.aggregatedForecast
                val editNotice = forecastEditNotice(
                    routeType = route.routeType,
                    waypoint = waypoint,
                    bundle = bundle
                )
                WaypointMapMarker(
                    id = waypoint.id,
                    latitude = waypoint.latitude,
                    longitude = waypoint.longitude,
                    title = waypoint.pointName,
                    status = aggregatedForecast?.conditionStatus,
                    statusExplanation = aggregatedForecast?.statusExplanation
                        ?: aggregatedForecast?.let(WeatherStatusExplainer::explain),
                    forecastMessage = bundle?.message,
                    forecastEditMessage = editNotice?.shortMessage,
                    isForecastOutdated = editNotice != null
                )
            }
        }.getOrElse {
            emptyList()
        }
    }

    private suspend fun buildForecastEditSummary(
        routeId: String,
        routeType: com.example.myapplication.model.RouteType,
        bundles: List<WaypointForecastBundle>
    ): String? {
        if (bundles.isEmpty()) return null
        val bundlesByWaypointId = bundles.associateBy { bundle -> bundle.waypointId }
        return runCatching {
            val notices = waypointsRepository.getWaypoints(routeId).mapNotNull { waypoint ->
                forecastEditNotice(
                    routeType = routeType,
                    waypoint = waypoint,
                    bundle = bundlesByWaypointId[waypoint.id]
                )
            }
            forecastEditSummary(notices)
        }.getOrNull()
    }

    private data class RouteItemDraft(
        val item: RouteListItem,
        val bundles: List<WaypointForecastBundle>
    )
}
