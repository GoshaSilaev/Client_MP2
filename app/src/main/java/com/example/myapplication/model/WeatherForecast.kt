package com.example.myapplication.model

enum class WeatherConditionStatus {
    FAVORABLE,
    ATTENTION,
    DANGEROUS
}

typealias WeatherStatus = WeatherConditionStatus

data class WeatherForecast(
    val id: String,
    val waypointId: String,
    val forecastTime: Long,
    val forecastWindowStart: Long? = null,
    val forecastWindowEnd: Long? = null,
    val worstForecastTime: Long? = null,
    val temperatureC: Double?,
    val temperatureMinC: Double? = null,
    val temperatureMaxC: Double? = null,
    val windSpeedMs: Double?,
    val windSpeedMinMs: Double? = null,
    val windSpeedMaxMs: Double? = null,
    val windDirectionDeg: Int?,
    val precipitationProbabilityPct: Int?,
    val precipitationProbabilityMaxPct: Int? = null,
    val precipitationIntensityMmH: Double?,
    val precipitationIntensityMaxMmH: Double? = null,
    val pressureHpa: Double?,
    val waveHeightM: Double? = null,
    val wavePeriodSeconds: Double? = null,
    val sourceType: String,
    val sourceName: String?,
    val lastUpdated: Long,
    val conditionStatus: WeatherConditionStatus,
    val statusExplanation: String? = null,
    val isPartialData: Boolean = false,
    val partialDataExplanation: String? = null,
    val coverageWarning: String? = null,
    val requestedLatitude: Double? = null,
    val requestedLongitude: Double? = null,
    val requestedArrivalTime: Long? = null,
    val requestedDepartureTime: Long? = null,
    val requestedRouteType: RouteType? = null
) {
    @Deprecated(
        message = "Use conditionStatus",
        replaceWith = ReplaceWith("conditionStatus")
    )
    val status: WeatherConditionStatus
        get() = conditionStatus
}

fun WeatherForecast.hasForecastWindow(): Boolean {
    val start = forecastWindowStart
    val end = forecastWindowEnd
    return start != null && end != null && end > start
}
