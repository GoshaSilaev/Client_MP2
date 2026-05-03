package com.example.myapplication.feature.waypoints.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.domain.validation.CoordinateInputParser
import com.example.myapplication.domain.weather.MockForecastTimeResolver
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Waypoint
import com.example.myapplication.navigation.AppDestinations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class WaypointEditViewModel(
    private val routeId: String,
    private val waypointId: String,
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository,
    private val nowProvider: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private data class RouteMapContext(
        val routeGeometry: List<GeoPoint>,
        val waypoints: List<Waypoint>
    )

    private val etaFormatter = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).apply {
        isLenient = false
        timeZone = TimeZone.getDefault()
    }

    private var loadedWaypoint: Waypoint? = null

    private val _uiState = MutableStateFlow(WaypointEditUiState())
    val uiState: StateFlow<WaypointEditUiState> = _uiState.asStateFlow()

    init {
        loadWaypoint()
    }

    fun loadWaypoint() {
        viewModelScope.launch {
            _uiState.value = WaypointEditUiState(isLoading = true)
            if (waypointId == AppDestinations.NEW_WAYPOINT_ID) {
                loadCreateMode()
                return@launch
            }

            runCatching {
                val routeMapContext = loadRouteMapContext()
                waypointsRepository.getWaypointById(routeId, waypointId)
                    ?.let { waypoint -> waypoint to routeMapContext }
            }.onSuccess { waypoint ->
                val loaded = waypoint?.first
                val routeMapContext = waypoint?.second
                if (loaded == null || routeMapContext == null) {
                    _uiState.value = WaypointEditUiState(
                        isLoading = false,
                        errorMessage = "Остановка не найдена"
                    )
                    return@onSuccess
                }
                loadedWaypoint = loaded
                _uiState.value = WaypointEditUiState(
                    isCreateMode = false,
                    isLoading = false,
                    screenTitle = "Остановка",
                    orderIndex = loaded.orderIndex,
                    pointName = loaded.pointName,
                    estimatedArrivalText = formatEta(loaded.estimatedArrivalTime),
                    etaForecastHint = buildEtaForecastHint(formatEta(loaded.estimatedArrivalTime)),
                    latitudeText = loaded.latitude.toString(),
                    longitudeText = loaded.longitude.toString(),
                    routeGeometry = routeMapContext.routeGeometry,
                    referencePoints = routeMapContext.waypoints
                        .filterNot { existing -> existing.id == loaded.id }
                        .map { existing -> GeoPoint(existing.latitude, existing.longitude) }
                )
            }.onFailure { error ->
                _uiState.value = WaypointEditUiState(
                    isLoading = false,
                    errorMessage = error.toUserMessage("Не удалось открыть остановку")
                )
            }
        }
    }

    fun onPointNameChange(value: String) {
        _uiState.value = _uiState.value.copy(
            pointName = value,
            pointNameError = null,
            errorMessage = null,
            infoMessage = null
        )
    }

    fun onEstimatedArrivalChange(value: String) {
        _uiState.value = _uiState.value.copy(
            estimatedArrivalText = value,
            estimatedArrivalError = null,
            etaForecastHint = buildEtaForecastHint(value),
            errorMessage = null,
            infoMessage = null
        )
    }

    fun onMapPointPicked(point: GeoPoint) {
        val state = _uiState.value
        val snappedPoint = point.snapToRouteGeometry(state.routeGeometry)
        _uiState.value = _uiState.value.copy(
            latitudeText = snappedPoint.latitude.toString(),
            longitudeText = snappedPoint.longitude.toString(),
            latitudeError = null,
            longitudeError = null,
            errorMessage = null,
            infoMessage = if (state.routeGeometry.isNotEmpty()) {
                "Остановка привязана к опорной точке линии."
            } else {
                "Место выбрано на карте"
            }
        )
    }

    fun save() {
        val state = _uiState.value

        if (state.isCreateMode && state.routeGeometry.isEmpty()) {
            _uiState.value = state.copy(
                errorMessage = "Сначала задай линию маршрута, потом добавь остановку."
            )
            return
        }

        if (state.pointName.isBlank()) {
            _uiState.value = state.copy(
                pointNameError = "Введите название остановки",
                errorMessage = null
            )
            return
        }

        val pointResult = CoordinateInputParser.geoPoint(
            latitudeRaw = state.latitudeText,
            longitudeRaw = state.longitudeText
        )
        val point = pointResult.point
        if (point == null) {
            _uiState.value = state.copy(
                latitudeError = pointResult.latitudeError,
                longitudeError = pointResult.longitudeError,
                errorMessage = null
            )
            return
        }
        val savedPoint = point.snapToRouteGeometry(state.routeGeometry)

        val eta = parseEta(state.estimatedArrivalText.trim())
        if (state.estimatedArrivalText.isNotBlank() && eta == null) {
            _uiState.value = state.copy(
                estimatedArrivalError = "Используй формат дд.мм.гггг чч:мм",
                errorMessage = null
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(
                isSaving = true,
                pointNameError = null,
                estimatedArrivalError = null,
                latitudeError = null,
                longitudeError = null,
                errorMessage = null,
                infoMessage = null,
                isSaved = false
            )
            runCatching {
                if (state.isCreateMode || loadedWaypoint == null) {
                    val created = Waypoint(
                        id = "wp-$routeId-${System.currentTimeMillis()}",
                        routeId = routeId,
                        latitude = savedPoint.latitude,
                        longitude = savedPoint.longitude,
                        pointName = state.pointName.trim(),
                        estimatedArrivalTime = eta,
                        orderIndex = state.orderIndex
                    )
                    waypointsRepository.upsertWaypoint(created)
                } else {
                    val source = loadedWaypoint
                        ?: throw IllegalStateException("Остановка не найдена")
                    val updated = source.copy(
                        pointName = state.pointName.trim(),
                        latitude = savedPoint.latitude,
                        longitude = savedPoint.longitude,
                        estimatedArrivalTime = eta,
                        orderIndex = state.orderIndex
                    )
                    waypointsRepository.updateWaypoint(updated)
                }
            }.onSuccess { saved ->
                loadedWaypoint = saved
                _uiState.value = _uiState.value.copy(
                    isCreateMode = false,
                    isSaving = false,
                    screenTitle = "Остановка",
                    orderIndex = saved.orderIndex,
                    pointName = saved.pointName,
                    estimatedArrivalText = formatEta(saved.estimatedArrivalTime),
                    latitudeText = saved.latitude.toString(),
                    longitudeText = saved.longitude.toString(),
                    infoMessage = "Остановка сохранена",
                    isSaved = true
                )
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = error.toUserMessage("Не удалось сохранить остановку")
                )
            }
        }
    }

    fun onSavedHandled() {
        _uiState.value = _uiState.value.copy(isSaved = false)
    }

    private suspend fun loadCreateMode() {
        runCatching {
            val routeMapContext = loadRouteMapContext()
            val count = routeMapContext.waypoints.size
            val eta = nowProvider() + (count + 1) * 3_600_000L
            if (routeMapContext.routeGeometry.isEmpty()) {
                return@runCatching WaypointEditUiState(
                    isCreateMode = true,
                    isLoading = false,
                    screenTitle = "Создание остановки",
                    orderIndex = count,
                    pointName = "Остановка ${count + 1}",
                    estimatedArrivalText = formatEta(eta),
                    etaForecastHint = buildEtaForecastHint(formatEta(eta)),
                    referencePoints = routeMapContext.waypoints.map { waypoint ->
                        GeoPoint(waypoint.latitude, waypoint.longitude)
                    },
                    infoMessage = "Сначала задай линию маршрута. Остановка создается на этой линии."
                )
            }
            val defaultPoint = resolveDefaultPoint(
                orderIndex = count,
                routeGeometry = routeMapContext.routeGeometry,
                existingWaypoints = routeMapContext.waypoints
            )
            WaypointEditUiState(
                isCreateMode = true,
                isLoading = false,
                screenTitle = "Создание остановки",
                orderIndex = count,
                pointName = "Остановка ${count + 1}",
                estimatedArrivalText = formatEta(eta),
                etaForecastHint = buildEtaForecastHint(formatEta(eta)),
                latitudeText = defaultPoint.latitude.toString(),
                longitudeText = defaultPoint.longitude.toString(),
                routeGeometry = routeMapContext.routeGeometry,
                referencePoints = routeMapContext.waypoints.map { waypoint ->
                    GeoPoint(waypoint.latitude, waypoint.longitude)
                },
                infoMessage = "Остановка поставлена на ближайшую опорную точку линии."
            )
        }.onSuccess { state ->
            _uiState.value = state
        }.onFailure { error ->
            _uiState.value = WaypointEditUiState(
                isCreateMode = true,
                isLoading = false,
                screenTitle = "Создание остановки",
                errorMessage = error.toUserMessage("Не удалось подготовить форму")
            )
        }
    }

    private suspend fun loadRouteMapContext(): RouteMapContext {
        val routeGeometry = authRepository.currentUser.value?.id
            ?.let { userId ->
                routesRepository.getRouteById(userId, routeId)?.geometry.orEmpty()
            }
            .orEmpty()
        val existingWaypoints = waypointsRepository.getWaypoints(routeId)
        return RouteMapContext(
            routeGeometry = routeGeometry,
            waypoints = existingWaypoints
        )
    }

    private fun resolveDefaultPoint(
        orderIndex: Int,
        routeGeometry: List<GeoPoint>,
        existingWaypoints: List<Waypoint>
    ): GeoPoint {
        if (routeGeometry.isNotEmpty()) {
            val geometryIndex = orderIndex.coerceAtMost(routeGeometry.lastIndex)
            return routeGeometry[geometryIndex]
        }
        if (existingWaypoints.isNotEmpty()) {
            val last = existingWaypoints.last()
            return GeoPoint(last.latitude, last.longitude)
        }
        return GeoPoint(59.9386, 30.3141)
    }

    private fun formatEta(timestamp: Long?): String {
        return timestamp?.let { etaFormatter.format(Date(it)) }.orEmpty()
    }

    private fun parseEta(text: String): Long? {
        if (text.isBlank()) return null
        return runCatching { etaFormatter.parse(text)?.time }.getOrNull()
    }

    private fun buildEtaForecastHint(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            return "Если время прохождения не задано, прогноз возьмет ближайшее доступное окно."
        }

        val eta = parseEta(trimmed) ?: return null
        return MockForecastTimeResolver.resolve(
            now = nowProvider(),
            estimatedArrivalTime = eta
        ).message ?: "Время прохождения попадает в доступное окно прогноза."
    }

    private fun GeoPoint.snapToRouteGeometry(routeGeometry: List<GeoPoint>): GeoPoint {
        return routeGeometry.minByOrNull { routePoint ->
            val dLat = routePoint.latitude - latitude
            val dLon = routePoint.longitude - longitude
            dLat * dLat + dLon * dLon
        } ?: this
    }

    companion object {
        fun factory(routeId: String, waypointId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WaypointEditViewModel(routeId, waypointId) as T
                }
            }
        }
    }
}
