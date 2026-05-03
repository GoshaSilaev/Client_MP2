package com.example.myapplication.domain.weather

import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastDataCompletenessTest {

    @Test
    fun `complete aggregated forecast hides partial source warning`() {
        val bundle = WaypointForecastBundle(
            waypointId = "wp-1",
            aggregatedForecast = forecast(id = "agg", sourceType = "AGGREGATED"),
            sourceForecasts = listOf(
                forecast(
                    id = "source",
                    sourceType = "SOURCE",
                    isPartialData = true,
                    partialDataExplanation = "Backend не вернул: precipitationProbabilityPct."
                )
            )
        )

        assertFalse(bundle.hasPartialData())
    }

    @Test
    fun `partial source warning is used when aggregated forecast is absent`() {
        val bundle = WaypointForecastBundle(
            waypointId = "wp-1",
            aggregatedForecast = null,
            sourceForecasts = listOf(
                forecast(
                    id = "source",
                    sourceType = "SOURCE",
                    isPartialData = true,
                    partialDataExplanation = "Backend не вернул: precipitationProbabilityPct."
                )
            )
        )

        assertTrue(bundle.hasPartialData())
        assertTrue(bundle.partialDataExplanation()!!.contains("precipitationProbabilityPct"))
    }

    private fun forecast(
        id: String,
        sourceType: String,
        isPartialData: Boolean = false,
        partialDataExplanation: String? = null
    ): WeatherForecast = WeatherForecast(
        id = id,
        waypointId = "wp-1",
        forecastTime = 100L,
        temperatureC = 12.0,
        windSpeedMs = 3.0,
        windDirectionDeg = 120,
        precipitationProbabilityPct = 17,
        precipitationIntensityMmH = 0.0,
        pressureHpa = 1010.0,
        sourceType = sourceType,
        sourceName = "test",
        lastUpdated = 200L,
        conditionStatus = WeatherConditionStatus.FAVORABLE,
        isPartialData = isPartialData,
        partialDataExplanation = partialDataExplanation
    )
}
