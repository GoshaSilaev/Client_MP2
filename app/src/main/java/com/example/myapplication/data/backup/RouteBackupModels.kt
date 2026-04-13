package com.example.myapplication.data.backup

import com.example.myapplication.model.Route
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WeatherForecast

data class RouteBackupSnapshot(
    val version: Int = 1,
    val exportedAt: Long,
    val sourceUserId: String,
    val routes: List<RouteBackupRoute>
)

data class RouteBackupRoute(
    val route: Route,
    val waypoints: List<RouteBackupWaypoint>
)

data class RouteBackupWaypoint(
    val waypoint: Waypoint,
    val forecasts: List<WeatherForecast>
)

data class RouteBackupFileInfo(
    val filePath: String,
    val exportedAt: Long,
    val routeCount: Int,
    val waypointCount: Int,
    val forecastCount: Int
)

data class RouteBackupExportResult(
    val filePath: String,
    val exportedAt: Long,
    val routeCount: Int,
    val waypointCount: Int,
    val forecastCount: Int
)

data class RouteBackupImportResult(
    val filePath: String,
    val exportedAt: Long,
    val routeCount: Int,
    val waypointCount: Int,
    val forecastCount: Int
)
