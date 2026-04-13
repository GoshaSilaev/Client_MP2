package com.example.myapplication.domain.weather

import com.example.myapplication.model.WeatherConditionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherConditionEvaluatorTest {

    @Test
    fun `returns favorable below thresholds`() {
        val result = WeatherConditionEvaluator.evaluate(
            windSpeedMs = 8.0,
            precipitationProbabilityPct = 35,
            precipitationIntensityMmH = 1.4
        )

        assertEquals(WeatherConditionStatus.FAVORABLE, result)
    }

    @Test
    fun `returns attention for strong wind`() {
        val result = WeatherConditionEvaluator.evaluate(
            windSpeedMs = 13.0,
            precipitationProbabilityPct = 20,
            precipitationIntensityMmH = null
        )

        assertEquals(WeatherConditionStatus.ATTENTION, result)
    }

    @Test
    fun `returns dangerous for very strong wind`() {
        val result = WeatherConditionEvaluator.evaluate(
            windSpeedMs = 18.2,
            precipitationProbabilityPct = 20,
            precipitationIntensityMmH = null
        )

        assertEquals(WeatherConditionStatus.DANGEROUS, result)
    }

    @Test
    fun `returns attention for high precipitation probability`() {
        val result = WeatherConditionEvaluator.evaluate(
            windSpeedMs = 4.0,
            precipitationProbabilityPct = 71,
            precipitationIntensityMmH = null
        )

        assertEquals(WeatherConditionStatus.ATTENTION, result)
    }

    @Test
    fun `returns attention for heavy precipitation intensity`() {
        val result = WeatherConditionEvaluator.evaluate(
            windSpeedMs = 4.0,
            precipitationProbabilityPct = 25,
            precipitationIntensityMmH = 16.0
        )

        assertEquals(WeatherConditionStatus.ATTENTION, result)
    }

    @Test
    fun `returns attention for moderate waves on water route`() {
        val result = WeatherConditionEvaluator.evaluate(
            windSpeedMs = 4.0,
            precipitationProbabilityPct = 20,
            precipitationIntensityMmH = null,
            waveHeightM = 1.4,
            wavePeriodSeconds = 4.0,
            isWaterRoute = true
        )

        assertEquals(WeatherConditionStatus.ATTENTION, result)
    }

    @Test
    fun `returns dangerous for large waves on water route`() {
        val result = WeatherConditionEvaluator.evaluate(
            windSpeedMs = 4.0,
            precipitationProbabilityPct = 20,
            precipitationIntensityMmH = null,
            waveHeightM = 2.5,
            wavePeriodSeconds = 6.0,
            isWaterRoute = true
        )

        assertEquals(WeatherConditionStatus.DANGEROUS, result)
    }

    @Test
    fun `max severity keeps more severe status`() {
        val result = WeatherConditionEvaluator.maxSeverity(
            first = WeatherConditionStatus.ATTENTION,
            second = WeatherConditionStatus.DANGEROUS
        )

        assertEquals(WeatherConditionStatus.DANGEROUS, result)
    }
}
