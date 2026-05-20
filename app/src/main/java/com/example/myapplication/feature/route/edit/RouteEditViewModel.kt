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
    private val focusWaypointId: String? = null,
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository,
    private val waypointsRepository: WaypointsRepository = AppContainer.waypointsRepository
) : ViewModel() {

    private var loadedRoute: Route? = null
    private var loadRequestId = 0

    private val _uiState = MutableStateFlow(RouteEditUiState(routeId = routeId))
    val uiState: StateFlow<RouteEditUiState> = _uiState.asStateFlow()

    init {
        loadRoute()
    }

    fun loadRoute() {
        val requestId = ++loadRequestId
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null,
                infoMessage = null
            )

            val userId = authRepository.currentUser.value?.id
            if (userId == null) {
                if (requestId != loadRequestId) return@launch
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
                    if (requestId != loadRequestId) return@onSuccess
                    val (route, waypoints) = result
                    val geometry = route.geometry.filterValidRoutePoints()
                    val validWaypoints = waypoints.filter { waypoint -> waypoint.hasValidCoordinates() }
                    val routeForEdit = route.copy(
                        geometry = geometry,
                        totalDistance = RouteDistanceCalculator.calculateTotalDistanceKm(geometry)
                    )
                    loadedRoute = routeForEdit
                    val recalculatedDistance = RouteDistanceCalculator.calculateTotalDistanceKm(geometry)
                    val focusedWaypoint = focusWaypointId?.let { waypointId ->
                        validWaypoints.firstOrNull { waypoint -> waypoint.id == waypointId }
                    }
                    val focusedIndex = focusedWaypoint?.let { waypoint ->
                        nearestPointIndex(
                            point = GeoPoint(waypoint.latitude, waypoint.longitude),
                            geometry = geometry
                        )
                    }
                    val focusedPoint = focusedIndex?.let(geometry::get)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        routeName = route.routeName,
                        routeNameError = null,
                        routeType = route.routeType,
                        geometryPoints = geometry,
                        stopPointIndexes = geometry.toStopPointIndexes(validWaypoints),
                        stopPointNames = geometry.toStopPointNames(validWaypoints),
                        stopArrivalTimes = geometry.toStopArrivalTimes(validWaypoints),
                        stopDurationHourTexts = geometry.toStopDurationHourTexts(validWaypoints),
                        stopArrivalTimeErrors = emptyMap(),
                        stopDurationHourErrors = emptyMap(),
                        selectedGeometryPointIndex = focusedIndex,
                        newPointLatitudeText = focusedPoint?.latitude?.toString().orEmpty(),
                        newPointLongitudeText = focusedPoint?.longitude?.toString().orEmpty(),
                        geometryPointCount = geometry.size,
                        totalDistanceKm = recalculatedDistance,
                        needsMapHomeRefresh = false,
                        errorMessage = null,
                        infoMessage = focusedWaypoint?.let { waypoint ->
                            "Открыта остановка «${waypoint.pointName}». Настрой дату и длительность у выбранной точки."
                        }
                    )
                }
                .onFailure { error ->
                    if (requestId != loadRequestId) return@onFailure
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
        if (!point.isValidRoutePoint()) return
        val updatedPoints = _uiState.value.geometryPoints + point
        updateGeometryState(
            points = updatedPoints,
            infoMessage = "Точка маршрута добавлена с карты",
            selectedIndex = updatedPoints.lastIndex,
            syncInputToSelected = true
        )
    }

    fun updateGeometryPointFromMap(index: Int, point: GeoPoint) {
        if (!point.isValidRoutePoint()) return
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
        val nextArrivalTimes = if (isStop) {
            state.stopArrivalTimes
        } else {
            state.stopArrivalTimes - index
        }
        val nextPointNames = if (isStop) {
            state.stopPointNames + (index to (state.stopPointNames[index] ?: "Точка ${index + 1}"))
        } else {
            state.stopPointNames - index
        }
        val nextDurationTexts = if (isStop) {
            state.stopDurationHourTexts + (index to state.stopDurationHourTexts[index].orEmpty())
        } else {
            state.stopDurationHourTexts - index
        }
        _uiState.value = state.copy(
            stopPointIndexes = nextStops,
            stopPointNames = nextPointNames,
            stopArrivalTimes = nextArrivalTimes,
            stopDurationHourTexts = nextDurationTexts,
            stopArrivalTimeErrors = state.stopArrivalTimeErrors - index,
            stopDurationHourErrors = state.stopDurationHourErrors - index,
            infoMessage = if (isStop) {
                "Точка ${index + 1} отмечена как остановка"
            } else {
                "Точка ${index + 1} больше не остановка"
            },
            errorMessage = null
        )
    }

    fun onStopPointNameChange(index: Int, value: String) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        _uiState.value = state.copy(
            stopPointNames = state.stopPointNames + (index to value),
            infoMessage = null,
            errorMessage = null
        )
    }

    fun onStopArrivalTimeSelected(index: Int, value: Long) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        _uiState.value = state.copy(
            stopArrivalTimes = state.stopArrivalTimes + (index to value),
            stopArrivalTimeErrors = state.stopArrivalTimeErrors - index,
            infoMessage = null,
            errorMessage = null
        )
    }

    fun onStopDurationHoursChange(index: Int, value: String) {
        val state = _uiState.value
        if (index !in state.geometryPoints.indices) return
        _uiState.value = state.copy(
            stopDurationHourTexts = state.stopDurationHourTexts + (index to value),
            stopDurationHourErrors = state.stopDurationHourErrors - index,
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
            stopPointNames = state.stopPointNames.shiftAfterRemove(index),
            stopArrivalTimes = state.stopArrivalTimes.shiftAfterRemove(index),
            stopDurationHourTexts = state.stopDurationHourTexts.shiftAfterRemove(index),
            stopArrivalTimeErrors = state.stopArrivalTimeErrors.shiftAfterRemove(index),
            stopDurationHourErrors = state.stopDurationHourErrors.shiftAfterRemove(index),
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
            stopPointNames = emptyMap(),
            stopArrivalTimes = emptyMap(),
            stopDurationHourTexts = emptyMap(),
            stopArrivalTimeErrors = emptyMap(),
            stopDurationHourErrors = emptyMap(),
            clearInput = true,
            selectedIndex = null
        )
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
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
                    namesByIndex = state.stopPointNames,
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
                    stopPointNames = state.stopPointNames
                        .filterKeys { index -> index in savedStopIndexes },
                    stopArrivalTimes = state.stopArrivalTimes
                        .filterKeys { index -> index in savedStopIndexes },
                    stopDurationHourTexts = state.stopDurationHourTexts
                        .filterKeys { index -> index in savedStopIndexes },
                    stopArrivalTimeErrors = emptyMap(),
                    stopDurationHourErrors = emptyMap(),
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
        stopPointNames: Map<Int, String> = _uiState.value.stopPointNames,
        stopArrivalTimes: Map<Int, Long> = _uiState.value.stopArrivalTimes,
        stopDurationHourTexts: Map<Int, String> = _uiState.value.stopDurationHourTexts,
        stopArrivalTimeErrors: Map<Int, String> = _uiState.value.stopArrivalTimeErrors,
        stopDurationHourErrors: Map<Int, String> = _uiState.value.stopDurationHourErrors,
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
            stopPointNames = stopPointNames.filterKeys { index -> index in points.indices },
            stopArrivalTimes = stopArrivalTimes.filterKeys { index -> index in points.indices },
            stopDurationHourTexts = stopDurationHourTexts.filterKeys { index -> index in points.indices },
            stopArrivalTimeErrors = stopArrivalTimeErrors.filterKeys { index -> index in points.indices },
            stopDurationHourErrors = stopDurationHourErrors.filterKeys { index -> index in points.indices },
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
            stopPointNames = state.stopPointNames.swap(index, targetIndex),
            stopArrivalTimes = state.stopArrivalTimes.swap(index, targetIndex),
            stopDurationHourTexts = state.stopDurationHourTexts.swap(index, targetIndex),
            stopArrivalTimeErrors = state.stopArrivalTimeErrors.swap(index, targetIndex),
            stopDurationHourErrors = state.stopDurationHourErrors.swap(index, targetIndex),
            selectedIndex = targetIndex,
            syncInputToSelected = true
        )
    }

    private fun parseStopTimes(state: RouteEditUiState): Map<Int, StopTimes>? {
        val arrivalErrors = mutableMapOf<Int, String>()
        val durationErrors = mutableMapOf<Int, String>()
        val parsed = state.stopPointIndexes.associateWith { index ->
            val arrivalTime = state.stopArrivalTimes[index]
            val durationHours = parseDurationHours(
                raw = state.stopDurationHourTexts[index],
                onError = { message -> durationErrors[index] = message }
            )
            val departureTime = durationHours?.let { hours ->
                arrivalTime?.plus((hours * 3_600_000L).toLong())
            }

            if (durationHours != null && arrivalTime == null) {
                arrivalErrors[index] = "Выбери дату"
            }
            StopTimes(arrivalTime = arrivalTime, departureTime = departureTime)
        }

        if (arrivalErrors.isNotEmpty() || durationErrors.isNotEmpty()) {
            _uiState.value = state.copy(
                stopArrivalTimeErrors = arrivalErrors,
                stopDurationHourErrors = durationErrors,
                errorMessage = "Проверь время стоянок",
                infoMessage = null
            )
            return null
        }
        return parsed
    }

    private fun parseDurationHours(raw: String?, onError: (String) -> Unit): Double? {
        val value = raw.orEmpty().trim()
        if (value.isBlank()) return null
        val hours = value.replace(',', '.').toDoubleOrNull()
        return when {
            hours == null -> {
                onError("Число часов")
                null
            }
            hours <= 0.0 -> {
                onError("Больше 0")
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
        namesByIndex: Map<Int, String>,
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
            val pointName = namesByIndex[routePointIndex]
                ?.trim()
                ?.takeIf { name -> name.isNotEmpty() }
                ?: existing?.pointName?.takeIf { name -> name.isNotBlank() }
                ?: "Точка ${routePointIndex + 1}"
            val waypoint = existing?.copy(
                latitude = point.latitude,
                longitude = point.longitude,
                pointName = pointName,
                estimatedArrivalTime = arrivalTime,
                estimatedDepartureTime = stopTimes?.departureTime,
                orderIndex = stopOrder
            ) ?: Waypoint(
                id = "wp-$routeId-$routePointIndex-$now",
                routeId = routeId,
                latitude = point.latitude,
                longitude = point.longitude,
                pointName = pointName,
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

    private fun List<GeoPoint>.toStopArrivalTimes(waypoints: List<Waypoint>): Map<Int, Long> {
        if (isEmpty()) return emptyMap()
        return waypoints.mapNotNull { waypoint ->
            val arrivalTime = waypoint.estimatedArrivalTime ?: return@mapNotNull null
            val index = nearestPointIndex(GeoPoint(waypoint.latitude, waypoint.longitude), this)
                ?: return@mapNotNull null
            index to arrivalTime
        }.toMap()
    }

    private fun List<GeoPoint>.toStopPointNames(waypoints: List<Waypoint>): Map<Int, String> {
        if (isEmpty()) return emptyMap()
        return waypoints.mapNotNull { waypoint ->
            val index = nearestPointIndex(GeoPoint(waypoint.latitude, waypoint.longitude), this)
                ?: return@mapNotNull null
            index to waypoint.pointName
        }.toMap()
    }

    private fun List<GeoPoint>.toStopDurationHourTexts(waypoints: List<Waypoint>): Map<Int, String> {
        if (isEmpty()) return emptyMap()
        return waypoints.mapNotNull { waypoint ->
            val arrivalTime = waypoint.estimatedArrivalTime ?: return@mapNotNull null
            val departureTime = waypoint.estimatedDepartureTime ?: return@mapNotNull null
            val index = nearestPointIndex(GeoPoint(waypoint.latitude, waypoint.longitude), this)
                ?: return@mapNotNull null
            if (departureTime <= arrivalTime) return@mapNotNull null
            val hours = (departureTime - arrivalTime) / 3_600_000.0
            index to hours.formatHours()
        }.toMap()
    }

    private fun List<Waypoint>.byNearestRoutePoint(geometry: List<GeoPoint>): Map<Int, Waypoint> {
        if (geometry.isEmpty()) return emptyMap()
        val usedIndexes = mutableSetOf<Int>()
        return filter { waypoint -> waypoint.hasValidCoordinates() }
            .sortedBy { waypoint -> waypoint.orderIndex }
            .mapNotNull { waypoint ->
                val index = nearestPointIndex(GeoPoint(waypoint.latitude, waypoint.longitude), geometry)
                    ?.takeIf { it !in usedIndexes }
                    ?: return@mapNotNull null
                usedIndexes += index
                index to waypoint
            }
            .toMap()
    }

    private fun List<GeoPoint>.filterValidRoutePoints(): List<GeoPoint> {
        return filter { point -> point.isValidRoutePoint() }
    }

    private fun GeoPoint.isValidRoutePoint(): Boolean {
        return latitude.isFinite() &&
            longitude.isFinite() &&
            latitude in -90.0..90.0 &&
            longitude in -180.0..180.0
    }

    private fun Waypoint.hasValidCoordinates(): Boolean {
        return latitude.isFinite() &&
            longitude.isFinite() &&
            latitude in -90.0..90.0 &&
            longitude in -180.0..180.0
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
        fun factory(
            routeId: String,
            focusWaypointId: String? = null
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RouteEditViewModel(
                        routeId = routeId,
                        focusWaypointId = focusWaypointId
                    ) as T
                }
            }
        }
    }
}
