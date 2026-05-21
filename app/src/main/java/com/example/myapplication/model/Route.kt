package com.example.myapplication.model

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

enum class RouteType {
    HIKING,
    WATER
}

data class Route(
    val id: String,
    val userId: String? = null,
    val routeName: String,
    val geometry: List<GeoPoint> = emptyList(),
    val totalDistance: Double = 0.0,
    val routeType: RouteType = RouteType.HIKING,
    val createdAt: Long,
    val updatedAt: Long,
    val remoteId: String? = null,
    val remoteUpdatedAt: Long? = null,
    val syncClientId: String? = null
)
