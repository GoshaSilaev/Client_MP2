package com.example.myapplication.domain.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockForecastTimeResolverTest {

    @Test
    fun `uses eta when it is inside available window`() {
        val now = 1_000L
        val eta = now + 5 * 60 * 60 * 1000L + 15 * 60 * 1000L

        val resolution = MockForecastTimeResolver.resolve(
            now = now,
            estimatedArrivalTime = eta
        )

        assertEquals(6 * 60 * 60 * 1000L, resolution.forecastTime)
        assertEquals(null, resolution.message)
    }

    @Test
    fun `uses fallback window when eta missing`() {
        val now = 2 * 60 * 60 * 1000L

        val resolution = MockForecastTimeResolver.resolve(
            now = now,
            estimatedArrivalTime = null
        )

        assertEquals(now + 3 * 60 * 60 * 1000L, resolution.forecastTime)
        assertTrue(resolution.message!!.contains("ETA не задано"))
    }

    @Test
    fun `caps forecast time when eta is too far`() {
        val now = 0L
        val eta = 90 * 60 * 60 * 1000L

        val resolution = MockForecastTimeResolver.resolve(
            now = now,
            estimatedArrivalTime = eta
        )

        assertEquals(72 * 60 * 60 * 1000L, resolution.forecastTime)
        assertTrue(resolution.message!!.contains("72 часов"))
    }

    @Test
    fun `uses fallback window when eta in past`() {
        val now = 10 * 60 * 60 * 1000L
        val eta = now - 30 * 60 * 1000L

        val resolution = MockForecastTimeResolver.resolve(
            now = now,
            estimatedArrivalTime = eta
        )

        assertEquals(now + 3 * 60 * 60 * 1000L, resolution.forecastTime)
        assertTrue(resolution.message!!.contains("в прошлом"))
    }
}
