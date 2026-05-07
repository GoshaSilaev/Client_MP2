package com.example.myapplication.domain.weather

import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.model.hasForecastWindow

object WeatherStatusExplainer {

    fun attach(forecast: WeatherForecast): WeatherForecast {
        if (!forecast.statusExplanation.isNullOrBlank()) return forecast
        return forecast.copy(statusExplanation = explain(forecast))
    }

    fun explainOrFallback(forecast: WeatherForecast): String {
        return forecast.statusExplanation ?: explain(forecast)
    }

    fun explain(
        forecast: WeatherForecast
    ): String {
        val reasons = mutableListOf<String>()
        val hasWindow = forecast.hasForecastWindow()

        val windSpeed = if (hasWindow) {
            forecast.windSpeedMaxMs ?: forecast.windSpeedMs
        } else {
            forecast.windSpeedMs
        }
        when {
            windSpeed != null && windSpeed > 17.0 ->
                reasons += "ветер ${windSpeed.format1()} м/с (> 17 м/с) => Опасно"

            windSpeed != null && windSpeed > 12.0 ->
                reasons += "ветер ${windSpeed.format1()} м/с (> 12 м/с) => минимум Внимание"
        }

        val intensity = if (hasWindow) {
            forecast.precipitationIntensityMaxMmH ?: forecast.precipitationIntensityMmH
        } else {
            forecast.precipitationIntensityMmH
        }
        if (intensity != null && intensity > 15.0) {
            reasons += "интенсивность осадков ${intensity.format1()} мм/ч (> 15 мм/ч) => минимум Внимание"
        }
        val precipitationProbability = if (hasWindow) {
            forecast.precipitationProbabilityMaxPct ?: forecast.precipitationProbabilityPct
        } else {
            forecast.precipitationProbabilityPct
        }
        if (precipitationProbability != null && precipitationProbability > 70) {
            reasons += "вероятность осадков $precipitationProbability% (> 70%) => минимум Внимание"
        }
        val waveHeight = forecast.waveHeightM
        when {
            waveHeight != null && waveHeight > 2.2 ->
                reasons += "высота волн ${waveHeight.format1()} м (> 2.2 м) => минимум Опасно"

            waveHeight != null && waveHeight > 1.2 ->
                reasons += "высота волн ${waveHeight.format1()} м (> 1.2 м) => минимум Внимание"
        }
        val wavePeriod = forecast.wavePeriodSeconds
        when {
            wavePeriod != null && wavePeriod > 5.8 ->
                reasons += "период волнения ${wavePeriod.format1()} с (> 5.8 с) => минимум Опасно"

            wavePeriod != null && wavePeriod > 4.5 ->
                reasons += "период волнения ${wavePeriod.format1()} с (> 4.5 с) => минимум Внимание"
        }

        if (reasons.isEmpty()) {
            reasons += "пороговые значения не превышены"
        }

        val statusLabel = when (forecast.conditionStatus) {
            WeatherConditionStatus.FAVORABLE -> "Благоприятно"
            WeatherConditionStatus.ATTENTION -> "Внимание"
            WeatherConditionStatus.DANGEROUS -> "Опасно"
        }

        return buildString {
            append("Итоговый статус: ")
            append(statusLabel)
            append(". Причины: ")
            append(reasons.joinToString(separator = "; "))
        }
    }

    private fun Double.format1(): String = "%.1f".format(this)

}
