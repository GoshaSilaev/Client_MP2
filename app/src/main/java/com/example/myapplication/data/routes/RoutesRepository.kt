package com.example.myapplication.data.routes

import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType

interface RoutesRepository {
    suspend fun getRoutes(userId: String): List<Route>
    suspend fun getRouteById(userId: String, routeId: String): Route?
    suspend fun createRoute(
        userId: String,
        routeName: String,
        routeType: RouteType = RouteType.HIKING
    ): Route
    suspend fun updateRoute(route: Route): Route
    suspend fun deleteRoute(userId: String, routeId: String)
}
