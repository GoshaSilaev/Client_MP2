package com.example.myapplication.data.remote.dto

data class DeletedRouteResponseDto(
    val routeId: String,
    val deletedAt: String
)

data class SyncRoutesResponseDto(
    val serverTime: String,
    val routes: List<RouteResponseDto> = emptyList(),
    val deletedRoutes: List<DeletedRouteResponseDto> = emptyList(),
    val forecastsIncluded: Boolean,
    val forecastStrategy: String
)

data class SyncRouteUpsertRequestDto(
    val clientRouteId: String,
    val routeId: String? = null,
    val baseUpdatedAt: String? = null,
    val routeName: String,
    val routeType: String,
    val geometry: String? = null,
    val totalDistance: Double? = null,
    val waypoints: List<WaypointRequestDto> = emptyList()
)

data class SyncRoutePushResultResponseDto(
    val clientRouteId: String,
    val status: String,
    val route: RouteResponseDto? = null,
    val serverRoute: RouteResponseDto? = null,
    val deletedAt: String? = null,
    val conflictCode: String? = null
)

data class SyncPushRoutesResponseDto(
    val serverTime: String,
    val results: List<SyncRoutePushResultResponseDto> = emptyList()
)

data class SyncRouteDeleteRequestDto(
    val clientRouteId: String,
    val routeId: String,
    val baseUpdatedAt: String? = null
)

data class SyncRouteDeleteResultResponseDto(
    val clientRouteId: String,
    val status: String,
    val deletedAt: String? = null,
    val serverRoute: RouteResponseDto? = null,
    val conflictCode: String? = null
)

data class SyncDeleteRoutesResponseDto(
    val serverTime: String,
    val results: List<SyncRouteDeleteResultResponseDto> = emptyList()
)
