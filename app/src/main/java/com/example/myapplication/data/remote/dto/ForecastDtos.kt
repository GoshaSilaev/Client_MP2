package com.example.myapplication.data.remote.dto

data class ForecastWaypointRequestDto(
    val clientWaypointId: String? = null,
    val latitude: Double,
    val longitude: Double,
    val pointName: String,
    val estimatedArrivalTime: String,
    val estimatedDepartureTime: String? = null,
    val orderIndex: Int
)

data class ForecastByWaypointsRequestDto(
    val routeType: String,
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
    val forecastWindowStart: String? = null,
    val forecastWindowEnd: String? = null,
    val worstForecastTime: String? = null,
    val temperatureC: Double? = null,
    val temperatureMinC: Double? = null,
    val temperatureMaxC: Double? = null,
    val windSpeedMs: Double? = null,
    val windSpeedMinMs: Double? = null,
    val windSpeedMaxMs: Double? = null,
    val windDirectionDeg: Double? = null,
    val precipitationProbabilityPct: Int? = null,
    val precipitationProbabilityMaxPct: Int? = null,
    val precipitationIntensityMmH: Double? = null,
    val precipitationIntensityMaxMmH: Double? = null,
    val pressureHpa: Double? = null,
    val waveHeightM: Double? = null,
    val waveHeightMaxM: Double? = null,
    val wavePeriodSeconds: Double? = null,
    val wavePeriodMaxSeconds: Double? = null,
    val sourceType: String,
    val sourceName: String? = null,
    val status: String? = null,
    val lastUpdated: String,
    val requestedAt: String? = null,
    val lowTimeAccuracyFlag: Boolean = false,
    val coverageWarning: String? = null
)

data class WaypointForecastResponseDto(
    val clientWaypointId: String? = null,
    val pointName: String,
    val latitude: Double,
    val longitude: Double,
    val estimatedArrivalTime: String,
    val estimatedDepartureTime: String? = null,
    val coverageWarning: String? = null,
    val aggregatedForecast: BackendWeatherForecastDto? = null,
    val forecastsBySource: List<BackendWeatherForecastDto> = emptyList(),
    val providerErrors: List<ForecastProviderErrorResponseDto> = emptyList()
)
