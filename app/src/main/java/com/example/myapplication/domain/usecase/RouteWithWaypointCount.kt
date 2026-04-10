package com.example.myapplication.domain.usecase

import com.example.myapplication.model.Route

data class RouteWithWaypointCount(
    val route: Route,
    val waypointCount: Int
)
