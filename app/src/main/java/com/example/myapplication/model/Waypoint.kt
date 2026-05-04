package com.example.myapplication.model

data class Waypoint(
    val id: String,
    val routeId: String,
    val latitude: Double,
    val longitude: Double,
    val pointName: String,
    val estimatedArrivalTime: Long? = null,
    val estimatedDepartureTime: Long? = null,
    val orderIndex: Int
)
