package com.example.myapplication.domain.weather

import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherStatusExplainerTest {

    @Test
    fun `explains favorable forecast with no threshold breach`() {
        val explanation = WeatherStatusExplainer.explain(
            forecast = forecast(
                windSpeedMs = 7.2,
                precipitationProbabilityPct = 20,
                precipitationIntensityMmH = 0.4,
                status = WeatherConditionStatus.FAVORABLE
            )
        )

        assertTrue(explanation.contains("Итоговый статус: Благоприятно"))
        assertTrue(explanation.contains("пороговые значения не превышены"))
    }

    @Test
    fun `explains dangerous forecast with wind reason`() {
        val explanation = WeatherStatusExplainer.explain(
            forecast = forecast(
                windSpeedMs = 18.4,
                precipitationProbabilityPct = 75,
                precipitationIntensityMmH = 3.0,
                status = WeatherConditionStatus.DANGEROUS
            )
        )

        assertTrue(explanation.contains("Итоговый статус: Опасно"))
        assertTrue(explanation.contains("ветер"))
        assertTrue(explanation.contains("> 17 м/с"))
        assertTrue(explanation.contains("вероятность осадков 75%"))
    }

    private fun forecast(
        windSpeedMs: Double,
        precipitationProbabilityPct: Int,
        precipitationIntensityMmH: Double?,
        status: WeatherConditionStatus
    ): WeatherForecast {
        return WeatherForecast(
            id = "wf-test",
            waypointId = "wp-test",
            forecastTime = 1_000L,
            temperatureC = 10.0,
            windSpeedMs = windSpeedMs,
            windDirectionDeg = 90,
            precipitationProbabilityPct = precipitationProbabilityPct,
            precipitationIntensityMmH = precipitationIntensityMmH,
            pressureHpa = 1012.0,
            sourceType = "AGGREGATED",
            sourceName = "Test",
            lastUpdated = 2_000L,
            conditionStatus = status
        )
    }
}
