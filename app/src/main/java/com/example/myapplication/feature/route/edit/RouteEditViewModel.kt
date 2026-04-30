package com.example.myapplication.feature.route.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.domain.route.RouteDistanceCalculator
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RouteEditViewModel(
    private val routeId: String,
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository
) : ViewModel() {

    private var loadedRoute: Route? = null

    private val _uiState = MutableStateFlow(RouteEditUiState(routeId = routeId))
    val uiState: StateFlow<RouteEditUiState> = _uiState.asStateFlow()

    init {
        loadRoute()
    }

    fun loadRoute() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )

            val userId = authRepository.currentUser.value?.id
            if (userId == null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Сессия не найдена. Войдите снова."
                )
                return@launch
            }

            runCatching { routesRepository.getRouteById(userId, routeId) }
                .onSuccess { route ->
                    if (route == null) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = "Маршрут не найден"
                        )
                        return@onSuccess
                    }
                    loadedRoute = route
                    val recalculatedDistance = RouteDistanceCalculator.calculateTotalDistanceKm(route.geometry)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        routeName = route.routeName,
                        routeNameError = null,
                        routeType = route.routeType,
                        geometryPoints = route.geometry,
                        selectedGeometryPointIndex = null,
                        geometryPointCount = route.geometry.size,
                        totalDistanceKm = recalculatedDistance,
                        needsMapHomeRefresh = false,
                        errorMessage = null
                    )
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Ошибка загрузки маршрута"
                    )
                }
        }
    }

    fun onRouteNameChange(value: String) {
        _uiState.value = _uiState.value.copy(
            routeName = value,
            routeNameError = null,
            errorMessage = null,
            infoMessage = null
        )
    }

    fun onRouteTypeChange(value: RouteType) {
        _uiState.value = _uiState.value.copy(
            routeType = value,
            errorMessage = null,
            infoMessage = null
        )
    }

    fun onNewLatitudeChange(value: String) {
        _uiState.value = _uiState.value.copy(
            newPointLatitudeText = value,
            newPointLatitudeError = null,
            errorMessage = null,
            infoMessage = null
        )
    }

    fun onNewLongitudeChange(value: String) {
        _uiState.value = _uiState.value.copy(
            newPointLongitudeText = value,
            newPointLongitudeError = null,
            errorMessage = null,
            infoMessage = null
        )
    }

    fun addGeometryPoint() {
        val state = _uiState.value
        val latitudeResult = validateLatitude(state.newPointLatitudeText)
        val longitudeResult = validateLongitude(state.newPointLongitudeText)
        if (latitudeResult.error != null || longitudeResult.error != null) {
            _uiState.value = state.copy(
                newPointLatitudeError = latitudeResult.error,
                newPointLongitudeError = longitudeResult.error,
                errorMessage = null
            )
            return
        }

        val updatedPoints = state.geometryPoints + GeoPoint(
            latitude = latitudeResult.value!!,
            longitude = longitudeResult.value!!
        )
        updateGeometryState(
            points = updatedPoints,
            infoMessage = "Точка добавлена",
            selectedIndex = updatedPoints.lastIndex,
            syncInputToSelected = true
        )
    }

    fun updateSelectedGeometryPoint() {
        val state = _uiState.value
        val selectedIndex = state.selectedGeometryPointIndex
        if (selectedIndex == null || selectedIndex !in state.geometryPoints.indices) {
            _uiState.value = state.copy(
                errorMessage = "Сначала выбери точку маршрута",
                infoMessage = null
            )
            return
        }

        val latitudeResult = validateLatitude(state.newPointLatitudeText)
        val longitudeResult = validateLongitude(state.newPointLongitudeText)
        if (latitudeResult.error != null || longitudeResult.error != null) {
            _uiState.value = state.copy(
                newPointLatitudeError = latitudeResult.error,
                newPointLongitudeError = longitudeResult.error,
                errorMessage = null
            )
            return
        }

        val updatedPoints = state.geometryPoints.toMutableList().apply {
            set(
                selectedIndex,
                GeoPoint(
                    latitude = latitudeResult.value!!,
                    longitude = longitudeResult.value!!
                )
            )
        }
        updateGeometryState(
            points = updatedPoints,
            infoMessage = "Точка обновлена вручную",
            selectedIndex = selectedIndex,
            syncInputToSelected = true
        )
    }

    fun addGeometryPointFromMap(point: GeoPoint) {
        val updatedPoints = _uiState.value.geometryPoints + point
        updateGeometryState(
            points = updatedPoints,
            infoMessage = "Точка добавлена с карты",
            selectedIndex = updatedPoints.lastIndex,
            syncInputToSelected = true
        )
    }

    fun updateGeometryPointFromMap(index: Int, point: GeoPoint) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        val updatedPoints = state.geometryPoints.toMutableList().apply {
            set(index, point)
        }
        updateGeometryState(
            points = updatedPoints,
            infoMessage = "Координаты точки обновлены на карте",
            selectedIndex = index,
            syncInputToSelected = true
        )
    }

    fun selectGeometryPoint(index: Int) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        val point = state.geometryPoints[index]
        _uiState.value = state.copy(
            selectedGeometryPointIndex = index,
            newPointLatitudeText = point.latitude.toString(),
            newPointLongitudeText = point.longitude.toString(),
            newPointLatitudeError = null,
            newPointLongitudeError = null,
            infoMessage = "Выбрана точка ${index + 1} для редактирования на карте",
            errorMessage = null
        )
    }

    fun removeGeometryPoint(index: Int) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        val updatedPoints = state.geometryPoints.toMutableList().apply { removeAt(index) }
        val selectedIndex = when {
            updatedPoints.isEmpty() -> null
            state.selectedGeometryPointIndex == null -> null
            state.selectedGeometryPointIndex == index -> index.coerceAtMost(updatedPoints.lastIndex)
            state.selectedGeometryPointIndex > index -> state.selectedGeometryPointIndex - 1
            else -> state.selectedGeometryPointIndex
        }
        updateGeometryState(
            points = updatedPoints,
            infoMessage = "Точка удалена",
            selectedIndex = selectedIndex,
            syncInputToSelected = selectedIndex != null,
            clearInput = selectedIndex == null
        )
    }

    fun moveGeometryPointUp(index: Int) {
        moveGeometryPoint(index = index, offset = -1)
    }

    fun moveGeometryPointDown(index: Int) {
        moveGeometryPoint(index = index, offset = 1)
    }

    fun clearGeometryPoints() {
        updateGeometryState(
            points = emptyList(),
            infoMessage = "Маршрут очищен",
            clearInput = true,
            selectedIndex = null
        )
    }

    fun save() {
        val state = _uiState.value
        if (state.routeName.isBlank()) {
            _uiState.value = state.copy(
                routeNameError = "Введите название маршрута",
                errorMessage = null
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(
                isSaving = true,
                routeNameError = null,
                errorMessage = null,
                infoMessage = null
            )
            val userId = authRepository.currentUser.value?.id
            if (userId == null) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = "Сессия не найдена. Войдите снова."
                )
                return@launch
            }

            runCatching {
                val existing = loadedRoute
                    ?: routesRepository.getRouteById(userId, routeId)
                    ?: throw IllegalStateException("Маршрут не найден")
                val recalculatedDistance = RouteDistanceCalculator.calculateTotalDistanceKm(state.geometryPoints)
                routesRepository.updateRoute(
                    existing.copy(
                        routeName = state.routeName.trim(),
                        routeType = state.routeType,
                        geometry = state.geometryPoints,
                        totalDistance = recalculatedDistance
                    )
                )
            }.onSuccess { updated ->
                loadedRoute = updated
                val selectedIndex = state.selectedGeometryPointIndex
                    ?.takeIf { index -> index in updated.geometry.indices }
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    routeName = updated.routeName,
                    routeType = updated.routeType,
                    geometryPoints = updated.geometry,
                    selectedGeometryPointIndex = selectedIndex,
                    geometryPointCount = updated.geometry.size,
                    totalDistanceKm = updated.totalDistance,
                    newPointLatitudeText = selectedIndex?.let { updated.geometry[it].latitude.toString() }.orEmpty(),
                    newPointLongitudeText = selectedIndex?.let { updated.geometry[it].longitude.toString() }.orEmpty(),
                    needsMapHomeRefresh = true,
                    infoMessage = "Маршрут сохранен"
                )
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = error.message ?: "Ошибка сохранения маршрута"
                )
            }
        }
    }

    private fun updateGeometryState(
        points: List<GeoPoint>,
        infoMessage: String,
        clearInput: Boolean = false,
        selectedIndex: Int? = _uiState.value.selectedGeometryPointIndex,
        syncInputToSelected: Boolean = false
    ) {
        val state = _uiState.value
        val distance = RouteDistanceCalculator.calculateTotalDistanceKm(points)
        val resolvedSelectedIndex = selectedIndex?.takeIf { index -> index in points.indices }
        val selectedPoint = resolvedSelectedIndex?.let(points::get)
        _uiState.value = state.copy(
            geometryPoints = points,
            selectedGeometryPointIndex = resolvedSelectedIndex,
            geometryPointCount = points.size,
            totalDistanceKm = distance,
            newPointLatitudeText = when {
                clearInput -> ""
                syncInputToSelected && selectedPoint != null -> selectedPoint.latitude.toString()
                else -> state.newPointLatitudeText
            },
            newPointLongitudeText = when {
                clearInput -> ""
                syncInputToSelected && selectedPoint != null -> selectedPoint.longitude.toString()
                else -> state.newPointLongitudeText
            },
            newPointLatitudeError = null,
            newPointLongitudeError = null,
            errorMessage = null,
            infoMessage = infoMessage
        )
    }

    private fun moveGeometryPoint(index: Int, offset: Int) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return

        val targetIndex = index + offset
        if (targetIndex !in state.geometryPoints.indices) return

        val updatedPoints = state.geometryPoints.toMutableList()
        val moved = updatedPoints.removeAt(index)
        updatedPoints.add(targetIndex, moved)

        updateGeometryState(
            points = updatedPoints,
            infoMessage = "Порядок геометрии обновлен",
            selectedIndex = targetIndex,
            syncInputToSelected = true
        )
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
        fun factory(routeId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RouteEditViewModel(routeId = routeId) as T
                }
            }
        }
    }
}
