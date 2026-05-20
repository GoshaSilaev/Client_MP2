package com.example.myapplication.feature.weather.common

import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherForecast
import kotlin.math.abs

private const val FORECAST_EDIT_TIME_TOLERANCE_MS = 60_000L
private const val FORECAST_EDIT_COORDINATE_TOLERANCE = 0.00001

data class ForecastEditNotice(
    val waypointId: String,
    val timeChanged: Boolean,
    val locationChanged: Boolean,
    val routeTypeChanged: Boolean = false,
    val shortMessage: String,
    val detailMessage: String
)

fun forecastEditNotice(
    routeType: RouteType? = null,
    waypoint: Waypoint,
    bundle: WaypointForecastBundle?
): ForecastEditNotice? {
    val forecast = bundle?.primaryForecastForEditNotice() ?: return null
    val locationChanged = waypointLocationChanged(waypoint, forecast)
    val timeChanged = waypointTimeChanged(waypoint, forecast)
    val routeTypeChanged = routeTypeChanged(routeType, forecast)
    if (!locationChanged && !timeChanged && !routeTypeChanged) return null

    val changedParts = buildList {
        if (timeChanged) add("время прохождения")
        if (locationChanged) add("место остановки")
        if (routeTypeChanged) add("тип маршрута")
    }.joinToString(separator = ", ")

    return ForecastEditNotice(
        waypointId = waypoint.id,
        timeChanged = timeChanged,
        locationChanged = locationChanged,
        routeTypeChanged = routeTypeChanged,
        shortMessage = "Внимание: прогноз может быть неактуален, изменено: $changedParts.",
        detailMessage = "Прогноз получен до последних правок. Изменено: $changedParts. " +
            "Обнови прогноз, чтобы он соответствовал текущим данным остановки."
    )
}

fun forecastEditSummary(notices: Collection<ForecastEditNotice>): String? {
    if (notices.isEmpty()) return null
    val affectedCount = notices.size
    val timeChangedCount = notices.count { notice -> notice.timeChanged }
    val details = if (timeChangedCount > 0) {
        " У $timeChangedCount ${stopWord(timeChangedCount)} изменено время прохождения."
    } else {
        ""
    }
    return "Внимание: у $affectedCount ${stopWord(affectedCount)} прогноз может быть неактуален после правок.$details"
}

private fun WaypointForecastBundle.primaryForecastForEditNotice(): WeatherForecast? {
    return aggregatedForecast ?: sourceForecasts.maxByOrNull { forecast -> forecast.lastUpdated }
}

private fun waypointTimeChanged(
    waypoint: Waypoint,
    forecast: WeatherForecast
): Boolean {
    val requestedArrivalTime = forecast.requestedArrivalTime ?: forecast.forecastWindowStart
    val requestedDepartureTime = forecast.requestedDepartureTime ?: forecast.forecastWindowEnd
    if (requestedArrivalTime == null && requestedDepartureTime == null) return false
    return timeChanged(waypoint.estimatedArrivalTime, requestedArrivalTime) ||
        timeChanged(waypoint.estimatedDepartureTime, requestedDepartureTime)
}

private fun waypointLocationChanged(
    waypoint: Waypoint,
    forecast: WeatherForecast
): Boolean {
    val requestedLatitude = forecast.requestedLatitude ?: return false
    val requestedLongitude = forecast.requestedLongitude ?: return false
    return abs(waypoint.latitude - requestedLatitude) > FORECAST_EDIT_COORDINATE_TOLERANCE ||
        abs(waypoint.longitude - requestedLongitude) > FORECAST_EDIT_COORDINATE_TOLERANCE
}

private fun routeTypeChanged(
    routeType: RouteType?,
    forecast: WeatherForecast
): Boolean {
    val requestedRouteType = forecast.requestedRouteType ?: return false
    return routeType != null && routeType != requestedRouteType
}

private fun timeChanged(current: Long?, forecasted: Long?): Boolean {
    if (current == null && forecasted == null) return false
    if (current == null || forecasted == null) return true
    return abs(current - forecasted) > FORECAST_EDIT_TIME_TOLERANCE_MS
}

private fun stopWord(count: Int): String {
    val lastTwo = count % 100
    val last = count % 10
    return when {
        lastTwo in 11..14 -> "остановок"
        last == 1 -> "остановки"
        last in 2..4 -> "остановок"
        else -> "остановок"
    }
}
