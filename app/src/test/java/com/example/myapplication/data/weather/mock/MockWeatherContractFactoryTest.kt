package com.example.myapplication.data.weather.mock

import com.example.myapplication.data.mock.MockForecastScenario
import com.example.myapplication.data.weather.contract.WaypointForecastRequest
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MockWeatherContractFactoryTest {

    private val factory = MockWeatherContractFactory()

    @Test
    fun `response keeps waypoint id and forecast time from request`() {
        val request = WaypointForecastRequest(
            waypointId = "wp-route-1-normal",
            latitude = 61.7865,
            longitude = 34.3469,
            routeType = RouteType.HIKING,
            estimatedArrivalTime = 10_000L,
            forecastTime = 12_000L,
            requestedAt = 9_000L
        )

        val response = factory.createWaypointForecastResponse(
            request = request,
            scenario = MockForecastScenario.NORMAL,
            refreshIteration = 0,
            message = "ok"
        )

        assertEquals(request.waypointId, response.waypointId)
        assertEquals(3, response.sourceForecasts.size)
        assertEquals(request.forecastTime, response.aggregatedForecast?.forecastTime)
        assertEquals("AGGREGATED", response.aggregatedForecast?.sourceType)
        assertEquals("ok", response.message)
        assertFalse(response.aggregatedForecast?.isPartialData == true)
    }

    @Test
    fun `single time aggregate does not expose ranges`() {
        val request = WaypointForecastRequest(
            waypointId = "wp-route-1-attention",
            latitude = 61.7921,
            longitude = 34.4022,
            routeType = RouteType.HIKING,
            estimatedArrivalTime = 10_000L,
            estimatedDepartureTime = null,
            forecastTime = 12_000L,
            requestedAt = 9_000L
        )

        val response = factory.createWaypointForecastResponse(
            request = request,
            scenario = MockForecastScenario.ATTENTION,
            refreshIteration = 0
        )

        val aggregated = response.aggregatedForecast
        assertNotNull(aggregated)
        assertNull(aggregated!!.forecastWindowStart)
        assertNull(aggregated.forecastWindowEnd)
        assertNull(aggregated.worstForecastTime)
        assertNull(aggregated.temperatureMinC)
        assertNull(aggregated.temperatureMaxC)
        assertNull(aggregated.windSpeedMinMs)
        assertNull(aggregated.windSpeedMaxMs)
        assertNull(aggregated.precipitationProbabilityMaxPct)
        assertNull(aggregated.precipitationIntensityMaxMmH)
    }

    @Test
    fun `stop duration aggregate exposes window ranges`() {
        val request = WaypointForecastRequest(
            waypointId = "wp-route-1-normal-camp",
            latitude = 61.8110,
            longitude = 34.4558,
            routeType = RouteType.HIKING,
            estimatedArrivalTime = 10_000L,
            estimatedDepartureTime = 40_000L,
            forecastTime = 12_000L,
            requestedAt = 9_000L
        )

        val response = factory.createWaypointForecastResponse(
            request = request,
            scenario = MockForecastScenario.NORMAL,
            refreshIteration = 0
        )

        val aggregated = response.aggregatedForecast
        assertNotNull(aggregated)
        assertEquals(10_000L, aggregated!!.forecastWindowStart)
        assertEquals(40_000L, aggregated.forecastWindowEnd)
        assertEquals(12_000L, aggregated.worstForecastTime)
        assertNotNull(aggregated.temperatureMinC)
        assertNotNull(aggregated.temperatureMaxC)
        assertNotNull(aggregated.windSpeedMinMs)
        assertNotNull(aggregated.windSpeedMaxMs)
        assertNotNull(aggregated.precipitationProbabilityMaxPct)
    }

    @Test
    fun `missing params scenario exposes explicit partial field metadata`() {
        val request = WaypointForecastRequest(
            waypointId = "wp-route-2-missing",
            latitude = 61.0140,
            longitude = 30.1751,
            routeType = RouteType.WATER,
            estimatedArrivalTime = 20_000L,
            forecastTime = 24_000L,
            requestedAt = 18_000L
        )

        val response = factory.createWaypointForecastResponse(
            request = request,
            scenario = MockForecastScenario.MISSING_PARAMS,
            refreshIteration = 0
        )

        val aggregated = response.aggregatedForecast
        assertNotNull(aggregated)
        assertTrue(aggregated!!.isPartialData)
        assertTrue(aggregated.missingFields.contains("интенсивность осадков"))
        assertTrue(aggregated.missingFields.contains("период волнения"))
        assertTrue(aggregated.missingFields.contains("высота волн"))
        assertTrue(aggregated.partialDataExplanation!!.contains("интенсивность осадков"))
    }

    @Test
    fun `dangerous water scenario keeps dangerous aggregated status and explanation`() {
        val request = WaypointForecastRequest(
            waypointId = "wp-route-2-dangerous",
            latitude = 61.0022,
            longitude = 30.1155,
            routeType = RouteType.WATER,
            estimatedArrivalTime = 30_000L,
            forecastTime = 36_000L,
            requestedAt = 21_000L
        )

        val response = factory.createWaypointForecastResponse(
            request = request,
            scenario = MockForecastScenario.DANGEROUS,
            refreshIteration = 1
        )

        val aggregated = response.aggregatedForecast
        assertNotNull(aggregated)
        assertEquals(WeatherConditionStatus.DANGEROUS, aggregated!!.conditionStatus)
        assertTrue(aggregated.statusExplanation!!.contains("Итоговый статус"))
    }
}
