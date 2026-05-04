package com.example.myapplication.data.weather

import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.model.WaypointForecastBundle

interface WeatherRepository {
    suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast?
    suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle?
    suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle>
    suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle>
    suspend fun refreshForecastByWaypointId(routeId: String, waypointId: String): WaypointForecastBundle? {
        return refreshForecastByRouteId(routeId).firstOrNull { bundle -> bundle.waypointId == waypointId }
    }
}
