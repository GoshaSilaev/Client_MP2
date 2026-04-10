package com.example.myapplication.data.routes

import com.example.myapplication.model.Route

interface RoutesRepository {
    suspend fun getRoutes(userId: String): List<Route>
    suspend fun getRouteById(userId: String, routeId: String): Route?
    suspend fun createRoute(userId: String, routeName: String): Route
    suspend fun deleteRoute(userId: String, routeId: String)
}
