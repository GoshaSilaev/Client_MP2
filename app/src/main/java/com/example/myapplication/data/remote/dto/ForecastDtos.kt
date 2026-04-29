package com.example.myapplication.data.remote.dto

data class ForecastWaypointRequestDto(
    val clientWaypointId: String? = null,
    val latitude: Double,
    val longitude: Double,
    val pointName: String,
    val estimatedArrivalTime: String,
    val orderIndex: Int
)

data class ForecastByWaypointsRequestDto(
    val waypoints: List<ForecastWaypointRequestDto>
)

data class ForecastProviderErrorResponseDto(
    val sourceName: String,
    val message: String
)

data class BackendWeatherForecastDto(
    val id: String,
    val waypointId: String,
    val forecastTime: String,
    val temperatureC: Double? = null,
    val windSpeedMs: Double? = null,
    val windDirectionDeg: Double? = null,
    val precipitationProbabilityPct: Int? = null,
    val precipitationIntensityMmH: Double? = null,
    val pressureHpa: Double? = null,
    val sourceType: String,
    val sourceName: String? = null,
    val status: String? = null,
    val lastUpdated: String,
    val requestedAt: String? = null,
    val lowTimeAccuracyFlag: Boolean = false
)

data class WaypointForecastResponseDto(
    val clientWaypointId: String? = null,
    val pointName: String,
    val latitude: Double,
    val longitude: Double,
    val estimatedArrivalTime: String,
    val aggregatedForecast: BackendWeatherForecastDto? = null,
    val forecastsBySource: List<BackendWeatherForecastDto> = emptyList(),
    val providerErrors: List<ForecastProviderErrorResponseDto> = emptyList()
)
