package com.example.myapplication.data.remote.dto

data class WaypointRequestDto(
    val id: String? = null,
    val latitude: Double,
    val longitude: Double,
    val pointName: String,
    val estimatedArrivalTime: String,
    val estimatedDepartureTime: String? = null,
    val orderIndex: Int
)

data class CreateRouteRequestDto(
    val routeName: String,
    val routeType: String,
    val geometry: String? = null,
    val totalDistance: Double? = null,
    val waypoints: List<WaypointRequestDto> = emptyList()
)

data class UpdateRouteRequestDto(
    val routeName: String,
    val routeType: String,
    val geometry: String? = null,
    val totalDistance: Double? = null,
    val waypoints: List<WaypointRequestDto> = emptyList()
)

data class WaypointResponseDto(
    val id: String,
    val routeId: String,
    val latitude: Double,
    val longitude: Double,
    val pointName: String,
    val estimatedArrivalTime: String,
    val estimatedDepartureTime: String? = null,
    val orderIndex: Int
)

data class RouteResponseDto(
    val id: String,
    val routeName: String,
    val routeType: String = "HIKING",
    val geometry: String? = null,
    val totalDistance: Double? = null,
    val createdAt: String,
    val updatedAt: String,
    val waypoints: List<WaypointResponseDto> = emptyList()
)
