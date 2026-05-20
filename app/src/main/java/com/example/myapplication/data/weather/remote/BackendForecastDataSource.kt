package com.example.myapplication.data.weather.remote

import com.example.myapplication.data.remote.api.ForecastApi
import com.example.myapplication.data.remote.toDomainBundle
import com.example.myapplication.data.remote.toForecastRequestDto
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle

class BackendForecastDataSource(
    private val forecastApi: ForecastApi
) {
    suspend fun requestForecastByWaypoints(
        waypoints: List<Waypoint>,
        routeType: RouteType
    ): List<WaypointForecastBundle> {
        if (waypoints.isEmpty()) return emptyList()
        return forecastApi.requestByWaypoints(waypoints.toForecastRequestDto(routeType = routeType))
            .map { response -> response.toDomainBundle(routeType = routeType) }
    }
}
