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
                waveHeightM = null,
                wavePeriodSeconds = null,
                status = WeatherConditionStatus.DANGEROUS
            )
        )

        assertTrue(explanation.contains("Итоговый статус: Опасно"))
        assertTrue(explanation.contains("ветер"))
        assertTrue(explanation.contains("> 17 м/с"))
        assertTrue(explanation.contains("вероятность осадков 75%"))
    }

    @Test
    fun `explains water risk with wave reasons`() {
        val explanation = WeatherStatusExplainer.explain(
            forecast = forecast(
                windSpeedMs = 6.0,
                precipitationProbabilityPct = 20,
                precipitationIntensityMmH = null,
                waveHeightM = 2.4,
                wavePeriodSeconds = 5.9,
                status = WeatherConditionStatus.DANGEROUS
            )
        )

        assertTrue(explanation.contains("высота волн"))
        assertTrue(explanation.contains("> 2.2 м"))
        assertTrue(explanation.contains("период волнения"))
        assertTrue(explanation.contains("> 5.8 с"))
        assertTrue(explanation.contains("Опасно"))
    }

    @Test
    fun `ignores range fields when forecast has no window`() {
        val explanation = WeatherStatusExplainer.explain(
            forecast = forecast(
                windSpeedMs = 6.0,
                precipitationProbabilityPct = 20,
                precipitationIntensityMmH = 0.2,
                status = WeatherConditionStatus.ATTENTION
            ).copy(
                windSpeedMaxMs = 19.0,
                precipitationProbabilityMaxPct = 90,
                precipitationIntensityMaxMmH = 20.0
            )
        )

        assertTrue(explanation.contains("пороговые значения не превышены"))
    }

    @Test
    fun `uses range fields when forecast has window`() {
        val explanation = WeatherStatusExplainer.explain(
            forecast = forecast(
                windSpeedMs = 6.0,
                precipitationProbabilityPct = 20,
                precipitationIntensityMmH = 0.2,
                status = WeatherConditionStatus.ATTENTION
            ).copy(
                forecastWindowStart = 1_000L,
                forecastWindowEnd = 5_000L,
                windSpeedMaxMs = 13.0
            )
        )

        assertTrue(explanation.contains("> 12 м/с"))
    }

    private fun forecast(
        windSpeedMs: Double,
        precipitationProbabilityPct: Int,
        precipitationIntensityMmH: Double?,
        waveHeightM: Double? = null,
        wavePeriodSeconds: Double? = null,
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
            waveHeightM = waveHeightM,
            wavePeriodSeconds = wavePeriodSeconds,
            sourceType = "AGGREGATED",
            sourceName = "Test",
            lastUpdated = 2_000L,
            conditionStatus = status
        )
    }
}
