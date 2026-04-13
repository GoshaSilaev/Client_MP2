package com.example.myapplication.domain.weather

import com.example.myapplication.model.WeatherConditionStatus

object WeatherConditionEvaluator {

    fun evaluate(
        windSpeedMs: Double,
        precipitationProbabilityPct: Int,
        precipitationIntensityMmH: Double?,
        waveHeightM: Double? = null,
        wavePeriodSeconds: Double? = null,
        isWaterRoute: Boolean = false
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

        val baseStatus = maxSeverity(byWind, byPrecipitation)
        if (!isWaterRoute) return baseStatus

        return maxSeverity(
            baseStatus,
            evaluateWater(
                waveHeightM = waveHeightM,
                wavePeriodSeconds = wavePeriodSeconds
            )
        )
    }

    fun evaluateWater(
        waveHeightM: Double?,
        wavePeriodSeconds: Double?
    ): WeatherConditionStatus {
        val byWaveHeight = when {
            (waveHeightM ?: 0.0) > 2.2 -> WeatherConditionStatus.DANGEROUS
            (waveHeightM ?: 0.0) > 1.2 -> WeatherConditionStatus.ATTENTION
            else -> WeatherConditionStatus.FAVORABLE
        }
        val byWavePeriod = when {
            (wavePeriodSeconds ?: 0.0) > 5.8 -> WeatherConditionStatus.DANGEROUS
            (wavePeriodSeconds ?: 0.0) > 4.5 -> WeatherConditionStatus.ATTENTION
            else -> WeatherConditionStatus.FAVORABLE
        }

        return maxSeverity(byWaveHeight, byWavePeriod)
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
