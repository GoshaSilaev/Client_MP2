package com.example.myapplication.feature.route.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.domain.route.RouteDistanceCalculator
import com.example.myapplication.domain.validation.CoordinateInputParser
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RouteEditViewModel(
    private val routeId: String,
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository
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

            runCatching {
                val route = routesRepository.getRouteById(userId, routeId)
                    ?: throw IllegalStateException("Маршрут не найден")
                val waypoints = waypointsRepository.getWaypoints(routeId)
                route to waypoints
            }
                .onSuccess { result ->
                    val (route, waypoints) = result
                    loadedRoute = route
                    val recalculatedDistance = RouteDistanceCalculator.calculateTotalDistanceKm(route.geometry)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        routeName = route.routeName,
                        routeNameError = null,
                        routeType = route.routeType,
                        geometryPoints = route.geometry,
                        stopPointIndexes = route.geometry.toStopPointIndexes(waypoints),
                        stopArrivalHourTexts = route.geometry.toStopArrivalHourTexts(waypoints),
                        stopDepartureHourTexts = route.geometry.toStopDepartureHourTexts(waypoints),
                        stopArrivalHourErrors = emptyMap(),
                        stopDepartureHourErrors = emptyMap(),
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
                        errorMessage = error.toUserMessage("Не удалось загрузить маршрут")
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
        val pointResult = CoordinateInputParser.geoPoint(
            latitudeRaw = state.newPointLatitudeText,
            longitudeRaw = state.newPointLongitudeText
        )
        val point = pointResult.point
        if (point == null) {
            _uiState.value = state.copy(
                newPointLatitudeError = pointResult.latitudeError,
                newPointLongitudeError = pointResult.longitudeError,
                errorMessage = null
            )
            return
        }

        val updatedPoints = state.geometryPoints + point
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

        val pointResult = CoordinateInputParser.geoPoint(
            latitudeRaw = state.newPointLatitudeText,
            longitudeRaw = state.newPointLongitudeText
        )
        val point = pointResult.point
        if (point == null) {
            _uiState.value = state.copy(
                newPointLatitudeError = pointResult.latitudeError,
                newPointLongitudeError = pointResult.longitudeError,
                errorMessage = null
            )
            return
        }

        val updatedPoints = state.geometryPoints.toMutableList().apply {
            set(
                selectedIndex,
                point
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
            infoMessage = "Точка маршрута добавлена с карты",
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
            infoMessage = "Точка маршрута обновлена на карте",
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
            infoMessage = "Выбрана точка маршрута ${index + 1}",
            errorMessage = null
        )
    }

    fun onStopPointToggle(index: Int, isStop: Boolean) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        val nextStops = if (isStop) {
            state.stopPointIndexes + index
        } else {
            state.stopPointIndexes - index
        }
        val nextArrivalTexts = if (isStop) {
            state.stopArrivalHourTexts + (index to state.stopArrivalHourTexts[index].orEmpty())
        } else {
            state.stopArrivalHourTexts - index
        }
        val nextDepartureTexts = if (isStop) {
            state.stopDepartureHourTexts + (index to state.stopDepartureHourTexts[index].orEmpty())
        } else {
            state.stopDepartureHourTexts - index
        }
        _uiState.value = state.copy(
            stopPointIndexes = nextStops,
            stopArrivalHourTexts = nextArrivalTexts,
            stopDepartureHourTexts = nextDepartureTexts,
            stopArrivalHourErrors = state.stopArrivalHourErrors - index,
            stopDepartureHourErrors = state.stopDepartureHourErrors - index,
            infoMessage = if (isStop) {
                "Точка ${index + 1} отмечена как остановка"
            } else {
                "Точка ${index + 1} больше не остановка"
            },
            errorMessage = null
        )
    }

    fun onStopArrivalHoursChange(index: Int, value: String) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        _uiState.value = state.copy(
            stopArrivalHourTexts = state.stopArrivalHourTexts + (index to value),
            stopArrivalHourErrors = state.stopArrivalHourErrors - index,
            infoMessage = null,
            errorMessage = null
        )
    }

    fun onStopDepartureHoursChange(index: Int, value: String) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        _uiState.value = state.copy(
            stopDepartureHourTexts = state.stopDepartureHourTexts + (index to value),
            stopDepartureHourErrors = state.stopDepartureHourErrors - index,
            infoMessage = null,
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
            stopPointIndexes = state.stopPointIndexes.shiftAfterRemove(index),
            stopArrivalHourTexts = state.stopArrivalHourTexts.shiftAfterRemove(index),
            stopDepartureHourTexts = state.stopDepartureHourTexts.shiftAfterRemove(index),
            stopArrivalHourErrors = state.stopArrivalHourErrors.shiftAfterRemove(index),
            stopDepartureHourErrors = state.stopDepartureHourErrors.shiftAfterRemove(index),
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
            stopPointIndexes = emptySet(),
            stopArrivalHourTexts = emptyMap(),
            stopDepartureHourTexts = emptyMap(),
            stopArrivalHourErrors = emptyMap(),
            stopDepartureHourErrors = emptyMap(),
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
        val stopTimes = parseStopTimes(state) ?: return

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
                val updated = routesRepository.updateRoute(
                    existing.copy(
                        routeName = state.routeName.trim(),
                        routeType = state.routeType,
                        geometry = state.geometryPoints,
                        totalDistance = recalculatedDistance
                    )
                )
                val waypoints = waypointsRepository.getWaypoints(routeId)
                val savedStopIndexes = syncStopWaypoints(
                    routeId = routeId,
                    oldGeometry = existing.geometry,
                    newGeometry = updated.geometry,
                    stopPointIndexes = state.stopPointIndexes,
                    timesByIndex = stopTimes,
                    existingWaypoints = waypoints
                )
                updated to savedStopIndexes
            }.onSuccess { result ->
                val (updated, savedStopIndexes) = result
                loadedRoute = updated
                val selectedIndex = state.selectedGeometryPointIndex
                    ?.takeIf { index -> index in updated.geometry.indices }
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    routeName = updated.routeName,
                    routeType = updated.routeType,
                    geometryPoints = updated.geometry,
                    stopPointIndexes = savedStopIndexes,
                    stopArrivalHourTexts = state.stopArrivalHourTexts
                        .filterKeys { index -> index in savedStopIndexes },
                    stopDepartureHourTexts = state.stopDepartureHourTexts
                        .filterKeys { index -> index in savedStopIndexes },
                    stopArrivalHourErrors = emptyMap(),
                    stopDepartureHourErrors = emptyMap(),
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
                    errorMessage = error.toUserMessage("Не удалось сохранить маршрут")
                )
            }
        }
    }

    private fun updateGeometryState(
        points: List<GeoPoint>,
        infoMessage: String,
        stopPointIndexes: Set<Int> = _uiState.value.stopPointIndexes,
        stopArrivalHourTexts: Map<Int, String> = _uiState.value.stopArrivalHourTexts,
        stopDepartureHourTexts: Map<Int, String> = _uiState.value.stopDepartureHourTexts,
        stopArrivalHourErrors: Map<Int, String> = _uiState.value.stopArrivalHourErrors,
        stopDepartureHourErrors: Map<Int, String> = _uiState.value.stopDepartureHourErrors,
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
            stopPointIndexes = stopPointIndexes.filter { index -> index in points.indices }.toSet(),
            stopArrivalHourTexts = stopArrivalHourTexts.filterKeys { index -> index in points.indices },
            stopDepartureHourTexts = stopDepartureHourTexts.filterKeys { index -> index in points.indices },
            stopArrivalHourErrors = stopArrivalHourErrors.filterKeys { index -> index in points.indices },
            stopDepartureHourErrors = stopDepartureHourErrors.filterKeys { index -> index in points.indices },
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
            infoMessage = "Порядок точек маршрута обновлен",
            stopPointIndexes = state.stopPointIndexes.swap(index, targetIndex),
            stopArrivalHourTexts = state.stopArrivalHourTexts.swap(index, targetIndex),
            stopDepartureHourTexts = state.stopDepartureHourTexts.swap(index, targetIndex),
            stopArrivalHourErrors = state.stopArrivalHourErrors.swap(index, targetIndex),
            stopDepartureHourErrors = state.stopDepartureHourErrors.swap(index, targetIndex),
            selectedIndex = targetIndex,
            syncInputToSelected = true
        )
    }

    private fun parseStopTimes(state: RouteEditUiState): Map<Int, StopTimes>? {
        val arrivalErrors = mutableMapOf<Int, String>()
        val departureErrors = mutableMapOf<Int, String>()
        val now = System.currentTimeMillis()
        val parsed = state.stopPointIndexes.associateWith { index ->
            val arrivalHours = parseHours(
                raw = state.stopArrivalHourTexts[index],
                onError = { message -> arrivalErrors[index] = message }
            )
            val departureHours = parseHours(
                raw = state.stopDepartureHourTexts[index],
                onError = { message -> departureErrors[index] = message }
            )
            val arrivalTime = arrivalHours?.let { hours -> now + (hours * 3_600_000L).toLong() }
            val departureTime = departureHours?.let { hours -> now + (hours * 3_600_000L).toLong() }

            when {
                departureHours != null && arrivalHours == null -> {
                    arrivalErrors[index] = "Укажи прибытие"
                }
                arrivalTime != null && departureTime != null && departureTime <= arrivalTime -> {
                    departureErrors[index] = "Позже прибытия"
                }
            }
            StopTimes(arrivalTime = arrivalTime, departureTime = departureTime)
        }

        if (arrivalErrors.isNotEmpty() || departureErrors.isNotEmpty()) {
            _uiState.value = state.copy(
                stopArrivalHourErrors = arrivalErrors,
                stopDepartureHourErrors = departureErrors,
                errorMessage = "Проверь время стоянок",
                infoMessage = null
            )
            return null
        }
        return parsed
    }

    private fun parseHours(raw: String?, onError: (String) -> Unit): Double? {
        val value = raw.orEmpty().trim()
        if (value.isBlank()) return null
        val hours = value.replace(',', '.').toDoubleOrNull()
        return when {
            hours == null -> {
                onError("Число часов")
                null
            }
            hours < 0.0 -> {
                onError("Не меньше 0")
                null
            }
            else -> hours
        }
    }

    private suspend fun syncStopWaypoints(
        routeId: String,
        oldGeometry: List<GeoPoint>,
        newGeometry: List<GeoPoint>,
        stopPointIndexes: Set<Int>,
        timesByIndex: Map<Int, StopTimes>,
        existingWaypoints: List<Waypoint>
    ): Set<Int> {
        val validStopIndexes = stopPointIndexes
            .filter { index -> index in newGeometry.indices }
            .sorted()
        val existingByOldPointIndex = existingWaypoints.byNearestRoutePoint(oldGeometry.ifEmpty { newGeometry })
        val existingByNewPointIndex = existingWaypoints.byNearestRoutePoint(newGeometry)
        val savedIds = mutableSetOf<String>()
        val now = System.currentTimeMillis()

        validStopIndexes.forEachIndexed { stopOrder, routePointIndex ->
            val point = newGeometry[routePointIndex]
            val existing = listOfNotNull(
                existingByNewPointIndex[routePointIndex],
                existingByOldPointIndex[routePointIndex]
            ).firstOrNull { waypoint -> waypoint.id !in savedIds }
            val stopTimes = timesByIndex[routePointIndex]
            val arrivalTime = stopTimes?.arrivalTime
                ?: existing?.estimatedArrivalTime
                ?: now + (stopOrder + 1) * 3_600_000L
            val waypoint = existing?.copy(
                latitude = point.latitude,
                longitude = point.longitude,
                pointName = existing.pointName.ifBlank { "Точка ${routePointIndex + 1}" },
                estimatedArrivalTime = arrivalTime,
                estimatedDepartureTime = stopTimes?.departureTime,
                orderIndex = stopOrder
            ) ?: Waypoint(
                id = "wp-$routeId-$routePointIndex-$now",
                routeId = routeId,
                latitude = point.latitude,
                longitude = point.longitude,
                pointName = "Точка ${routePointIndex + 1}",
                estimatedArrivalTime = arrivalTime,
                estimatedDepartureTime = stopTimes?.departureTime,
                orderIndex = stopOrder
            )
            val saved = waypointsRepository.upsertWaypoint(waypoint)
            savedIds += saved.id
        }

        existingWaypoints
            .filterNot { waypoint -> waypoint.id in savedIds }
            .forEach { waypoint -> waypointsRepository.deleteWaypoint(routeId, waypoint.id) }

        return validStopIndexes.toSet()
    }

    private fun List<GeoPoint>.toStopPointIndexes(waypoints: List<Waypoint>): Set<Int> {
        if (isEmpty()) return emptySet()
        return waypoints.mapNotNull { waypoint ->
            nearestPointIndex(GeoPoint(waypoint.latitude, waypoint.longitude), this)
        }.toSet()
    }

    private fun List<GeoPoint>.toStopArrivalHourTexts(waypoints: List<Waypoint>): Map<Int, String> {
        if (isEmpty()) return emptyMap()
        val now = System.currentTimeMillis()
        return waypoints.mapNotNull { waypoint ->
            val arrivalTime = waypoint.estimatedArrivalTime ?: return@mapNotNull null
            val index = nearestPointIndex(GeoPoint(waypoint.latitude, waypoint.longitude), this)
                ?: return@mapNotNull null
            if (arrivalTime <= now) return@mapNotNull null
            val hours = ((arrivalTime - now).coerceAtLeast(0L)) / 3_600_000.0
            index to hours.formatHours()
        }.toMap()
    }

    private fun List<GeoPoint>.toStopDepartureHourTexts(waypoints: List<Waypoint>): Map<Int, String> {
        if (isEmpty()) return emptyMap()
        val now = System.currentTimeMillis()
        return waypoints.mapNotNull { waypoint ->
            val departureTime = waypoint.estimatedDepartureTime ?: return@mapNotNull null
            val index = nearestPointIndex(GeoPoint(waypoint.latitude, waypoint.longitude), this)
                ?: return@mapNotNull null
            if (departureTime <= now) return@mapNotNull null
            val hours = ((departureTime - now).coerceAtLeast(0L)) / 3_600_000.0
            index to hours.formatHours()
        }.toMap()
    }

    private fun List<Waypoint>.byNearestRoutePoint(geometry: List<GeoPoint>): Map<Int, Waypoint> {
        if (geometry.isEmpty()) return emptyMap()
        val usedIndexes = mutableSetOf<Int>()
        return sortedBy { waypoint -> waypoint.orderIndex }
            .mapNotNull { waypoint ->
                val index = nearestPointIndex(GeoPoint(waypoint.latitude, waypoint.longitude), geometry)
                    ?.takeIf { it !in usedIndexes }
                    ?: return@mapNotNull null
                usedIndexes += index
                index to waypoint
            }
            .toMap()
    }

    private fun nearestPointIndex(point: GeoPoint, geometry: List<GeoPoint>): Int? {
        if (geometry.isEmpty()) return null
        return geometry.indices.minBy { index ->
            val candidate = geometry[index]
            val latitudeDelta = point.latitude - candidate.latitude
            val longitudeDelta = point.longitude - candidate.longitude
            latitudeDelta * latitudeDelta + longitudeDelta * longitudeDelta
        }
    }

    private fun Set<Int>.shiftAfterRemove(removedIndex: Int): Set<Int> {
        return mapNotNull { index ->
            when {
                index == removedIndex -> null
                index > removedIndex -> index - 1
                else -> index
            }
        }.toSet()
    }

    private fun <T> Map<Int, T>.shiftAfterRemove(removedIndex: Int): Map<Int, T> {
        return mapNotNull { (index, value) ->
            when {
                index == removedIndex -> null
                index > removedIndex -> index - 1 to value
                else -> index to value
            }
        }.toMap()
    }

    private fun Set<Int>.swap(first: Int, second: Int): Set<Int> {
        return map { index ->
            when (index) {
                first -> second
                second -> first
                else -> index
            }
        }.toSet()
    }

    private fun <T> Map<Int, T>.swap(first: Int, second: Int): Map<Int, T> {
        return mapKeys { (index, _) ->
            when (index) {
                first -> second
                second -> first
                else -> index
            }
        }
    }

    private fun Double.formatHours(): String {
        val rounded = kotlin.math.round(this * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }

    private data class StopTimes(
        val arrivalTime: Long?,
        val departureTime: Long?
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
