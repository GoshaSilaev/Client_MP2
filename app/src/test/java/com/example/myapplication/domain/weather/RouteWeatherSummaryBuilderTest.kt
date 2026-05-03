package com.example.myapplication.domain.weather

import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteWeatherSummaryBuilderTest {

    @Test
    fun `returns no forecast summary for empty bundles`() {
        val summary = RouteWeatherSummaryBuilder.fromBundles(emptyList())

        assertEquals(null, summary.status)
        assertEquals(false, summary.isStale)
        assertTrue(summary.summaryText.contains("не запрашивался"))
    }

    @Test
    fun `returns worst status across aggregated forecasts`() {
        val summary = RouteWeatherSummaryBuilder.fromBundles(
            listOf(
                bundle("wp-1", WeatherConditionStatus.FAVORABLE),
                bundle("wp-2", WeatherConditionStatus.DANGEROUS)
            )
        )

        assertEquals(WeatherConditionStatus.DANGEROUS, summary.status)
        assertEquals(false, summary.isStale)
        assertTrue(summary.summaryText.contains("всем остановкам"))
    }

    @Test
    fun `returns no forecast yet when every point has no aggregate`() {
        val summary = RouteWeatherSummaryBuilder.fromBundles(
            listOf(
                WaypointForecastBundle(
                    waypointId = "wp-1",
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null
                ),
                WaypointForecastBundle(
                    waypointId = "wp-2",
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null
                )
            )
        )

        assertEquals(null, summary.status)
        assertEquals(false, summary.isStale)
        assertTrue(summary.summaryText.contains("еще не получен"))
    }

    @Test
    fun `returns stale and missing summary when route mixed`() {
        val summary = RouteWeatherSummaryBuilder.fromBundles(
            listOf(
                bundle("wp-1", WeatherConditionStatus.ATTENTION, isStale = true),
                WaypointForecastBundle(
                    waypointId = "wp-2",
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null
                )
            )
        )

        assertEquals(WeatherConditionStatus.ATTENTION, summary.status)
        assertEquals(true, summary.isStale)
        assertTrue(summary.summaryText.contains("устарела"))
        assertTrue(summary.summaryText.contains("без прогноза"))
    }

    private fun bundle(
        waypointId: String,
        status: WeatherConditionStatus,
        isStale: Boolean = false
    ): WaypointForecastBundle {
        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = emptyList(),
            aggregatedForecast = WeatherForecast(
                id = "wf-$waypointId",
                waypointId = waypointId,
                forecastTime = 10L,
                temperatureC = 10.0,
                windSpeedMs = 6.0,
                windDirectionDeg = 120,
                precipitationProbabilityPct = 20,
                precipitationIntensityMmH = null,
                pressureHpa = 1012.0,
                sourceType = "AGGREGATED",
                sourceName = "Демо-агрегатор",
                lastUpdated = 5L,
                conditionStatus = status
            ),
            isStale = isStale
        )
    }
}
