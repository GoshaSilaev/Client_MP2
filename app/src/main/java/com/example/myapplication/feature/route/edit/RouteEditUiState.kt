package com.example.myapplication.feature.route.edit

import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.RouteType

data class RouteEditUiState(
    val routeId: String = "",
    val isLoading: Boolean = true,
    val routeName: String = "",
    val routeNameError: String? = null,
    val routeType: RouteType = RouteType.HIKING,
    val geometryPoints: List<GeoPoint> = emptyList(),
    val stopPointIndexes: Set<Int> = emptySet(),
    val stopPointNames: Map<Int, String> = emptyMap(),
    val stopArrivalTimes: Map<Int, Long> = emptyMap(),
    val stopDurationHourTexts: Map<Int, String> = emptyMap(),
    val stopArrivalTimeErrors: Map<Int, String> = emptyMap(),
    val stopDurationHourErrors: Map<Int, String> = emptyMap(),
    val selectedGeometryPointIndex: Int? = null,
    val newPointLatitudeText: String = "",
    val newPointLatitudeError: String? = null,
    val newPointLongitudeText: String = "",
    val newPointLongitudeError: String? = null,
    val geometryPointCount: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val isSaving: Boolean = false,
    val needsMapHomeRefresh: Boolean = false,
    val infoMessage: String? = null,
    val errorMessage: String? = null
)
