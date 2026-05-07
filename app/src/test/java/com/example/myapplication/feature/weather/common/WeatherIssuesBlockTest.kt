package com.example.myapplication.feature.weather.common

import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherIssuesBlockTest {

    @Test
    fun `build issues lists each exceeded weather threshold`() {
        val forecast = WeatherForecast(
            id = "wf-1",
            waypointId = "wp-1",
            forecastTime = 10_000L,
            temperatureC = 10.0,
            windSpeedMs = 18.0,
            windDirectionDeg = 90,
            precipitationProbabilityPct = 75,
            precipitationIntensityMmH = 16.0,
            pressureHpa = 1008.0,
            sourceType = "AGGREGATED",
            sourceName = "test",
            lastUpdated = 9_000L,
            conditionStatus = WeatherConditionStatus.DANGEROUS
        )

        val issues = buildWeatherIssueUi(forecast, useImperialUnits = false)

        assertEquals(3, issues.size)
        assertTrue(issues.any { issue -> issue.title == "Сильный ветер" })
        assertTrue(issues.any { issue -> issue.title == "Сильные осадки" })
        assertTrue(issues.any { issue -> issue.title == "Высокая вероятность осадков" })
    }

    @Test
    fun `build issues returns empty list for favorable forecast`() {
        val forecast = WeatherForecast(
            id = "wf-1",
            waypointId = "wp-1",
            forecastTime = 10_000L,
            temperatureC = 10.0,
            windSpeedMs = 4.0,
            windDirectionDeg = 90,
            precipitationProbabilityPct = 10,
            precipitationIntensityMmH = 0.0,
            pressureHpa = 1008.0,
            sourceType = "AGGREGATED",
            sourceName = "test",
            lastUpdated = 9_000L,
            conditionStatus = WeatherConditionStatus.FAVORABLE
        )

        val issues = buildWeatherIssueUi(forecast, useImperialUnits = false)

        assertTrue(issues.isEmpty())
    }

    @Test
    fun `build issues ignores range fields without forecast window`() {
        val forecast = WeatherForecast(
            id = "wf-1",
            waypointId = "wp-1",
            forecastTime = 10_000L,
            temperatureC = 10.0,
            windSpeedMs = 6.0,
            windSpeedMaxMs = 19.0,
            windDirectionDeg = 90,
            precipitationProbabilityPct = 20,
            precipitationProbabilityMaxPct = 90,
            precipitationIntensityMmH = 0.2,
            precipitationIntensityMaxMmH = 20.0,
            pressureHpa = 1008.0,
            sourceType = "AGGREGATED",
            sourceName = "test",
            lastUpdated = 9_000L,
            conditionStatus = WeatherConditionStatus.ATTENTION
        )

        val issues = buildWeatherIssueUi(forecast, useImperialUnits = false)

        assertEquals(1, issues.size)
        assertEquals("Неблагоприятный статус", issues.single().title)
    }
}
