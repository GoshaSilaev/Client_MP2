package com.example.myapplication.feature.weather.common

import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast
import kotlin.math.abs

private const val FORECAST_EDIT_CLOCK_TOLERANCE_MS = 1_000L
private const val FORECAST_EDIT_TIME_TOLERANCE_MS = 60_000L

data class ForecastEditNotice(
    val waypointId: String,
    val timeChanged: Boolean,
    val routeChangedAfterForecast: Boolean,
    val shortMessage: String,
    val detailMessage: String
)

fun forecastEditNotice(
    routeUpdatedAt: Long?,
    waypoint: Waypoint,
    bundle: WaypointForecastBundle?
): ForecastEditNotice? {
    val forecast = bundle?.primaryForecastForEditNotice() ?: return null
    val routeChangedAfterForecast = routeUpdatedAt != null &&
        routeUpdatedAt - forecast.lastUpdated > FORECAST_EDIT_CLOCK_TOLERANCE_MS
    val timeChanged = waypointTimeChanged(waypoint, forecast)
    if (!routeChangedAfterForecast && !timeChanged) return null

    val changedParts = buildList {
        if (timeChanged) add("время прохождения")
        if (routeChangedAfterForecast) add("маршрут или точка")
    }.joinToString(separator = ", ")

    return ForecastEditNotice(
        waypointId = waypoint.id,
        timeChanged = timeChanged,
        routeChangedAfterForecast = routeChangedAfterForecast,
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
    val hasStoredWindow = forecast.forecastWindowStart != null || forecast.forecastWindowEnd != null
    if (!hasStoredWindow) return false
    return timeChanged(waypoint.estimatedArrivalTime, forecast.forecastWindowStart) ||
        timeChanged(waypoint.estimatedDepartureTime, forecast.forecastWindowEnd)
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
