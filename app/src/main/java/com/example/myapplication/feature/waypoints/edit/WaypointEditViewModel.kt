package com.example.myapplication.feature.waypoints.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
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
                        errorMessage = "Точка не найдена"
                    )
                    return@onSuccess
                }
                loadedWaypoint = loaded
                _uiState.value = WaypointEditUiState(
                    isCreateMode = false,
                    isLoading = false,
                    screenTitle = "Редактирование точки",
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
                    errorMessage = error.message ?: "Ошибка загрузки точки"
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

    fun onLatitudeChange(value: String) {
        _uiState.value = _uiState.value.copy(
            latitudeText = value,
            latitudeError = null,
            errorMessage = null,
            infoMessage = null
        )
    }

    fun onLongitudeChange(value: String) {
        _uiState.value = _uiState.value.copy(
            longitudeText = value,
            longitudeError = null,
            errorMessage = null,
            infoMessage = null
        )
    }

    fun onMapPointPicked(point: GeoPoint) {
        _uiState.value = _uiState.value.copy(
            latitudeText = point.latitude.toString(),
            longitudeText = point.longitude.toString(),
            latitudeError = null,
            longitudeError = null,
            errorMessage = null,
            infoMessage = "Координаты выбраны на карте"
        )
    }

    fun save() {
        val state = _uiState.value

        if (state.pointName.isBlank()) {
            _uiState.value = state.copy(
                pointNameError = "Введите название точки",
                errorMessage = null
            )
            return
        }

        val latitudeResult = validateLatitude(state.latitudeText)
        val longitudeResult = validateLongitude(state.longitudeText)
        if (latitudeResult.error != null || longitudeResult.error != null) {
            _uiState.value = state.copy(
                latitudeError = latitudeResult.error,
                longitudeError = longitudeResult.error,
                errorMessage = null
            )
            return
        }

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
                        latitude = latitudeResult.value!!,
                        longitude = longitudeResult.value!!,
                        pointName = state.pointName.trim(),
                        estimatedArrivalTime = eta,
                        orderIndex = state.orderIndex
                    )
                    waypointsRepository.upsertWaypoint(created)
                } else {
                    val source = loadedWaypoint
                        ?: throw IllegalStateException("Точка не найдена")
                    val updated = source.copy(
                        pointName = state.pointName.trim(),
                        latitude = latitudeResult.value!!,
                        longitude = longitudeResult.value!!,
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
                    screenTitle = "Редактирование точки",
                    orderIndex = saved.orderIndex,
                    pointName = saved.pointName,
                    estimatedArrivalText = formatEta(saved.estimatedArrivalTime),
                    latitudeText = saved.latitude.toString(),
                    longitudeText = saved.longitude.toString(),
                    infoMessage = "Точка сохранена",
                    isSaved = true
                )
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = error.message ?: "Ошибка сохранения"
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
            val defaultPoint = resolveDefaultPoint(
                orderIndex = count,
                routeGeometry = routeMapContext.routeGeometry,
                existingWaypoints = routeMapContext.waypoints
            )
            val eta = nowProvider() + (count + 1) * 3_600_000L
            WaypointEditUiState(
                isCreateMode = true,
                isLoading = false,
                screenTitle = "Создание точки",
                orderIndex = count,
                pointName = "Точка ${count + 1}",
                estimatedArrivalText = formatEta(eta),
                etaForecastHint = buildEtaForecastHint(formatEta(eta)),
                latitudeText = defaultPoint.latitude.toString(),
                longitudeText = defaultPoint.longitude.toString(),
                routeGeometry = routeMapContext.routeGeometry,
                referencePoints = routeMapContext.waypoints.map { waypoint ->
                    GeoPoint(waypoint.latitude, waypoint.longitude)
                },
                infoMessage = "Используй координаты маршрута или введи вручную"
            )
        }.onSuccess { state ->
            _uiState.value = state
        }.onFailure { error ->
            _uiState.value = WaypointEditUiState(
                isCreateMode = true,
                isLoading = false,
                screenTitle = "Создание точки",
                errorMessage = error.message ?: "Ошибка инициализации формы"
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

    private fun validateLatitude(raw: String): ValidationResult {
        val value = raw.trim().toDoubleOrNull()
            ?: return ValidationResult(error = "Введите число от -90 до 90")
        if (value !in -90.0..90.0) {
            return ValidationResult(error = "Широта должна быть в диапазоне -90..90")
        }
        return ValidationResult(value = value)
    }

    private fun validateLongitude(raw: String): ValidationResult {
        val value = raw.trim().toDoubleOrNull()
            ?: return ValidationResult(error = "Введите число от -180 до 180")
        if (value !in -180.0..180.0) {
            return ValidationResult(error = "Долгота должна быть в диапазоне -180..180")
        }
        return ValidationResult(value = value)
    }

    private data class ValidationResult(
        val value: Double? = null,
        val error: String? = null
    )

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
