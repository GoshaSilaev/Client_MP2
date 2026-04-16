package com.example.myapplication.domain.sync

import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteSyncPendingResolverTest {

    @Test
    fun `marks route dirty when forecast newer than last sync`() {
        assertTrue(
            RouteSyncPendingResolver.isPendingSync(
                lastSyncTimestamp = 100L,
                routeUpdatedAt = 50L,
                bundles = listOf(bundle(lastUpdated = 150L))
            )
        )
    }

    @Test
    fun `keeps route clean when route and forecast older than last sync`() {
        assertTrue(
            !RouteSyncPendingResolver.isPendingSync(
                lastSyncTimestamp = 200L,
                routeUpdatedAt = 50L,
                bundles = listOf(bundle(lastUpdated = 150L))
            )
        )
    }

    @Test
    fun `latest content timestamp uses newest forecast`() {
        assertEquals(
            300L,
            RouteSyncPendingResolver.latestContentTimestamp(
                routeUpdatedAt = 120L,
                bundles = listOf(
                    bundle(lastUpdated = 180L),
                    bundle(lastUpdated = 300L)
                )
            )
        )
    }

    private fun bundle(lastUpdated: Long): WaypointForecastBundle {
        return WaypointForecastBundle(
            waypointId = "wp-$lastUpdated",
            sourceForecasts = emptyList(),
            aggregatedForecast = WeatherForecast(
                id = "wf-$lastUpdated",
                waypointId = "wp-$lastUpdated",
                forecastTime = lastUpdated + 10L,
                temperatureC = 10.0,
                windSpeedMs = 5.0,
                windDirectionDeg = 90,
                precipitationProbabilityPct = 10,
                precipitationIntensityMmH = null,
                pressureHpa = 1012.0,
                sourceType = "AGGREGATED",
                sourceName = "Mock Aggregator",
                lastUpdated = lastUpdated,
                conditionStatus = WeatherConditionStatus.FAVORABLE
            )
        )
    }
}
