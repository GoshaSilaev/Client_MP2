package com.example.myapplication.domain.weather

import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast

object WeatherStatusExplainer {

    fun explain(
        forecast: WeatherForecast
    ): String {
        val reasons = mutableListOf<String>()

        when {
            forecast.windSpeedMs > 17.0 ->
                reasons += "ветер ${forecast.windSpeedMs.format1()} м/с (> 17 м/с) => Опасно"

            forecast.windSpeedMs > 12.0 ->
                reasons += "ветер ${forecast.windSpeedMs.format1()} м/с (> 12 м/с) => минимум Внимание"
        }

        val intensity = forecast.precipitationIntensityMmH
        if (intensity != null && intensity > 15.0) {
            reasons += "интенсивность осадков ${intensity.format1()} мм/ч (> 15 мм/ч) => минимум Внимание"
        }
        if (forecast.precipitationProbabilityPct > 70) {
            reasons += "вероятность осадков ${forecast.precipitationProbabilityPct}% (> 70%) => минимум Внимание"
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
