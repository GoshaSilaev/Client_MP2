package com.example.myapplication.data.weather.contract

import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast

data class WaypointForecastRequest(
    val waypointId: String,
    val latitude: Double,
    val longitude: Double,
    val routeType: RouteType,
    val estimatedArrivalTime: Long?,
    val estimatedDepartureTime: Long? = null,
    val forecastTime: Long,
    val requestedAt: Long
)

data class WaypointForecastResponse(
    val waypointId: String,
    val sourceForecasts: List<ForecastPayload>,
    val aggregatedForecast: ForecastPayload?,
    val message: String? = null
)

data class ForecastPayload(
    val id: String,
    val waypointId: String,
    val forecastTime: Long,
    val forecastWindowStart: Long? = null,
    val forecastWindowEnd: Long? = null,
    val worstForecastTime: Long? = null,
    val temperatureC: Double,
    val temperatureMinC: Double? = null,
    val temperatureMaxC: Double? = null,
    val windSpeedMs: Double,
    val windSpeedMinMs: Double? = null,
    val windSpeedMaxMs: Double? = null,
    val windDirectionDeg: Int,
    val precipitationProbabilityPct: Int,
    val precipitationProbabilityMaxPct: Int? = null,
    val precipitationIntensityMmH: Double?,
    val precipitationIntensityMaxMmH: Double? = null,
    val pressureHpa: Double,
    val waveHeightM: Double?,
    val wavePeriodSeconds: Double?,
    val sourceType: String,
    val sourceName: String?,
    val lastUpdated: Long,
    val conditionStatus: WeatherConditionStatus,
    val statusExplanation: String? = null,
    val isPartialData: Boolean = false,
    val partialDataExplanation: String? = null,
    val missingFields: Set<String> = emptySet()
)

fun ForecastPayload.toDomain(): WeatherForecast {
    return WeatherForecast(
        id = id,
        waypointId = waypointId,
        forecastTime = forecastTime,
        forecastWindowStart = forecastWindowStart,
        forecastWindowEnd = forecastWindowEnd,
        worstForecastTime = worstForecastTime,
        temperatureC = temperatureC,
        temperatureMinC = temperatureMinC,
        temperatureMaxC = temperatureMaxC,
        windSpeedMs = windSpeedMs,
        windSpeedMinMs = windSpeedMinMs,
        windSpeedMaxMs = windSpeedMaxMs,
        windDirectionDeg = windDirectionDeg,
        precipitationProbabilityPct = precipitationProbabilityPct,
        precipitationProbabilityMaxPct = precipitationProbabilityMaxPct,
        precipitationIntensityMmH = precipitationIntensityMmH,
        precipitationIntensityMaxMmH = precipitationIntensityMaxMmH,
        pressureHpa = pressureHpa,
        waveHeightM = waveHeightM,
        wavePeriodSeconds = wavePeriodSeconds,
        sourceType = sourceType,
        sourceName = sourceName,
        lastUpdated = lastUpdated,
        conditionStatus = conditionStatus,
        statusExplanation = statusExplanation,
        isPartialData = isPartialData,
        partialDataExplanation = partialDataExplanation
    )
}

fun WaypointForecastResponse.toDomainBundle(): WaypointForecastBundle {
    return WaypointForecastBundle(
        waypointId = waypointId,
        sourceForecasts = sourceForecasts
            .map(ForecastPayload::toDomain)
            .sortedBy { forecast -> forecast.sourceName ?: forecast.id },
        aggregatedForecast = aggregatedForecast?.toDomain(),
        message = message
    )
}
