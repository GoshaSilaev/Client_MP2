package com.example.myapplication.model

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class Route(
    val id: String,
    val userId: String,
    val routeName: String,
    val geometry: List<GeoPoint> = emptyList(),
    val totalDistance: Double = 0.0,
    val createdAt: Long,
    val updatedAt: Long
)
