package com.example.myapplication.model

enum class WeatherStatus {
    FAVORABLE,
    ATTENTION,
    DANGEROUS
}

data class WeatherForecast(
    val id: String,
    val waypointId: String,
    val forecastTime: Long,
    val temperatureC: Double,
    val windSpeedMs: Double,
    val windDirectionDeg: Int,
    val precipitationProbabilityPct: Int,
    val precipitationIntensityMmH: Double,
    val pressure: Double,
    val sourceType: String,
    val sourceName: String,
    val lastUpdated: Long,
    val status: WeatherStatus
)
