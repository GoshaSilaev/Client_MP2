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
    val temperatureC: Double?,
    val windSpeedMs: Double?,
    val windDirectionDeg: Int?,
    val precipitationProbabilityPct: Int?,
    val precipitationIntensityMmH: Double?,
    val pressureHpa: Double?,
    val waveHeightM: Double? = null,
    val wavePeriodSeconds: Double? = null,
    val sourceType: String,
    val sourceName: String?,
    val lastUpdated: Long,
    val conditionStatus: WeatherConditionStatus,
    val statusExplanation: String? = null,
    val isPartialData: Boolean = false,
    val partialDataExplanation: String? = null
) {
    @Deprecated(
        message = "Use conditionStatus",
        replaceWith = ReplaceWith("conditionStatus")
    )
    val status: WeatherConditionStatus
        get() = conditionStatus
}
