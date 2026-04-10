package com.example.myapplication.domain.weather

import com.example.myapplication.model.WeatherConditionStatus

object WeatherConditionEvaluator {

    fun evaluate(
        windSpeedMs: Double,
        precipitationProbabilityPct: Int,
        precipitationIntensityMmH: Double?
    ): WeatherConditionStatus {
        val byWind = when {
            windSpeedMs > 17.0 -> WeatherConditionStatus.DANGEROUS
            windSpeedMs > 12.0 -> WeatherConditionStatus.ATTENTION
            else -> WeatherConditionStatus.FAVORABLE
        }

        val byPrecipitation = when {
            (precipitationIntensityMmH ?: 0.0) > 15.0 -> WeatherConditionStatus.ATTENTION
            precipitationProbabilityPct > 70 -> WeatherConditionStatus.ATTENTION
            else -> WeatherConditionStatus.FAVORABLE
        }

        return maxSeverity(byWind, byPrecipitation)
    }

    fun maxSeverity(
        first: WeatherConditionStatus,
        second: WeatherConditionStatus
    ): WeatherConditionStatus {
        return if (severity(first) >= severity(second)) first else second
    }

    private fun severity(status: WeatherConditionStatus): Int {
        return when (status) {
            WeatherConditionStatus.FAVORABLE -> 0
            WeatherConditionStatus.ATTENTION -> 1
            WeatherConditionStatus.DANGEROUS -> 2
        }
    }
}
