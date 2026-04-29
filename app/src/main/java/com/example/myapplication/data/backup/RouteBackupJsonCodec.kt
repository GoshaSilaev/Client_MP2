package com.example.myapplication.data.backup

import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.json.JSONArray
import org.json.JSONObject

object RouteBackupJsonCodec {

    fun encode(snapshot: RouteBackupSnapshot): String {
        return JSONObject()
            .put("version", snapshot.version)
            .put("exportedAt", snapshot.exportedAt)
            .put("sourceUserId", snapshot.sourceUserId)
            .put(
                "routes",
                JSONArray().apply {
                    snapshot.routes.forEach { routeItem ->
                        put(encodeRoute(routeItem))
                    }
                }
            )
            .toString(2)
    }

    fun decode(rawJson: String): RouteBackupSnapshot {
        val root = JSONObject(rawJson)
        val routes = root.getJSONArray("routes").toRouteItems()
        return RouteBackupSnapshot(
            version = root.optInt("version", 1),
            exportedAt = root.getLong("exportedAt"),
            sourceUserId = root.getString("sourceUserId"),
            routes = routes
        )
    }

    private fun encodeRoute(item: RouteBackupRoute): JSONObject {
        return JSONObject()
            .put(
                "route",
                JSONObject()
                    .put("id", item.route.id)
                    .putNullable("userId", item.route.userId)
                    .put("routeName", item.route.routeName)
                    .put(
                        "geometry",
                        JSONArray().apply {
                            item.route.geometry.forEach { point ->
                                put(
                                    JSONObject()
                                        .put("latitude", point.latitude)
                                        .put("longitude", point.longitude)
                                )
                            }
                        }
                    )
                    .put("totalDistance", item.route.totalDistance)
                    .put("routeType", item.route.routeType.name)
                    .put("createdAt", item.route.createdAt)
                    .put("updatedAt", item.route.updatedAt)
                    .putNullable("remoteId", item.route.remoteId)
                    .putNullable("remoteUpdatedAt", item.route.remoteUpdatedAt)
            )
            .put(
                "waypoints",
                JSONArray().apply {
                    item.waypoints.forEach { waypointItem ->
                        put(encodeWaypoint(waypointItem))
                    }
                }
            )
    }

    private fun encodeWaypoint(item: RouteBackupWaypoint): JSONObject {
        return JSONObject()
            .put(
                "waypoint",
                JSONObject()
                    .put("id", item.waypoint.id)
                    .put("routeId", item.waypoint.routeId)
                    .put("latitude", item.waypoint.latitude)
                    .put("longitude", item.waypoint.longitude)
                    .put("pointName", item.waypoint.pointName)
                    .putNullable("estimatedArrivalTime", item.waypoint.estimatedArrivalTime)
                    .put("orderIndex", item.waypoint.orderIndex)
            )
            .put(
                "forecasts",
                JSONArray().apply {
                    item.forecasts.forEach { forecast ->
                        put(
                            JSONObject()
                                .put("id", forecast.id)
                                .put("waypointId", forecast.waypointId)
                                .put("forecastTime", forecast.forecastTime)
                                .putNullable("temperatureC", forecast.temperatureC)
                                .putNullable("windSpeedMs", forecast.windSpeedMs)
                                .putNullable("windDirectionDeg", forecast.windDirectionDeg)
                                .putNullable("precipitationProbabilityPct", forecast.precipitationProbabilityPct)
                                .putNullable("precipitationIntensityMmH", forecast.precipitationIntensityMmH)
                                .putNullable("pressureHpa", forecast.pressureHpa)
                                .putNullable("waveHeightM", forecast.waveHeightM)
                                .putNullable("wavePeriodSeconds", forecast.wavePeriodSeconds)
                                .put("sourceType", forecast.sourceType)
                                .putNullable("sourceName", forecast.sourceName)
                                .put("lastUpdated", forecast.lastUpdated)
                                .put("conditionStatus", forecast.conditionStatus.name)
                                .putNullable("statusExplanation", forecast.statusExplanation)
                                .put("isPartialData", forecast.isPartialData)
                                .putNullable("partialDataExplanation", forecast.partialDataExplanation)
                        )
                    }
                }
            )
    }

    private fun JSONArray.toRouteItems(): List<RouteBackupRoute> {
        return List(length()) { index ->
            val item = getJSONObject(index)
            val routeJson = item.getJSONObject("route")
            val route = Route(
                id = routeJson.getString("id"),
                userId = routeJson.optNullableString("userId"),
                routeName = routeJson.getString("routeName"),
                geometry = routeJson.getJSONArray("geometry").toGeoPoints(),
                totalDistance = routeJson.getDouble("totalDistance"),
                routeType = runCatching {
                    RouteType.valueOf(routeJson.getString("routeType"))
                }.getOrDefault(RouteType.HIKING),
                createdAt = routeJson.getLong("createdAt"),
                updatedAt = routeJson.getLong("updatedAt"),
                remoteId = routeJson.optNullableString("remoteId"),
                remoteUpdatedAt = routeJson.optNullableLong("remoteUpdatedAt")
            )
            val waypoints = item.getJSONArray("waypoints").toWaypointItems()
            RouteBackupRoute(route = route, waypoints = waypoints)
        }
    }

    private fun JSONArray.toWaypointItems(): List<RouteBackupWaypoint> {
        return List(length()) { index ->
            val item = getJSONObject(index)
            val waypointJson = item.getJSONObject("waypoint")
            val waypoint = Waypoint(
                id = waypointJson.getString("id"),
                routeId = waypointJson.getString("routeId"),
                latitude = waypointJson.getDouble("latitude"),
                longitude = waypointJson.getDouble("longitude"),
                pointName = waypointJson.getString("pointName"),
                estimatedArrivalTime = waypointJson.optNullableLong("estimatedArrivalTime"),
                orderIndex = waypointJson.getInt("orderIndex")
            )
            val forecasts = item.getJSONArray("forecasts").toForecasts()
            RouteBackupWaypoint(waypoint = waypoint, forecasts = forecasts)
        }
    }

    private fun JSONArray.toGeoPoints(): List<GeoPoint> {
        return List(length()) { index ->
            val item = getJSONObject(index)
            GeoPoint(
                latitude = item.getDouble("latitude"),
                longitude = item.getDouble("longitude")
            )
        }
    }

    private fun JSONArray.toForecasts(): List<WeatherForecast> {
        return List(length()) { index ->
            val item = getJSONObject(index)
            WeatherForecast(
                id = item.getString("id"),
                waypointId = item.getString("waypointId"),
                forecastTime = item.getLong("forecastTime"),
                temperatureC = item.optNullableDouble("temperatureC"),
                windSpeedMs = item.optNullableDouble("windSpeedMs"),
                windDirectionDeg = item.optNullableInt("windDirectionDeg"),
                precipitationProbabilityPct = item.optNullableInt("precipitationProbabilityPct"),
                precipitationIntensityMmH = item.optNullableDouble("precipitationIntensityMmH"),
                pressureHpa = item.optNullableDouble("pressureHpa"),
                waveHeightM = item.optNullableDouble("waveHeightM"),
                wavePeriodSeconds = item.optNullableDouble("wavePeriodSeconds"),
                sourceType = item.getString("sourceType"),
                sourceName = item.optNullableString("sourceName"),
                lastUpdated = item.getLong("lastUpdated"),
                conditionStatus = runCatching {
                    WeatherConditionStatus.valueOf(item.getString("conditionStatus"))
                }.getOrDefault(WeatherConditionStatus.FAVORABLE),
                statusExplanation = item.optNullableString("statusExplanation"),
                isPartialData = item.optBoolean("isPartialData", false),
                partialDataExplanation = item.optNullableString("partialDataExplanation")
            )
        }
    }

    private fun JSONObject.putNullable(key: String, value: Any?): JSONObject {
        return put(key, value ?: JSONObject.NULL)
    }

    private fun JSONObject.optNullableString(key: String): String? {
        return if (!has(key) || isNull(key)) null else getString(key)
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        return if (!has(key) || isNull(key)) null else getLong(key)
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        return if (!has(key) || isNull(key)) null else getDouble(key)
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        return if (!has(key) || isNull(key)) null else getInt(key)
    }
}
