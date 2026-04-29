package com.example.myapplication.data.remote

import com.example.myapplication.data.remote.dto.BackendWeatherForecastDto
import com.example.myapplication.data.remote.dto.WaypointForecastResponseDto
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.WeatherConditionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendMappersTest {

    @Test
    fun `time mapper parses backend instants with and without fraction`() {
        assertEquals(1_767_261_600_000L, BackendTime.parseMillis("2026-01-01T10:00:00Z"))
        assertEquals(1_767_261_600_123L, BackendTime.parseMillis("2026-01-01T10:00:00.123456Z"))
        assertEquals("2026-01-01T10:00:00.000Z", BackendTime.formatMillis(1_767_261_600_000L))
    }

    @Test
    fun `geometry mapper supports local pipe format and json arrays`() {
        val points = listOf(
            GeoPoint(60.1, 30.2),
            GeoPoint(60.3, 30.4)
        )
        val encoded = BackendGeometryMapper.encode(points)

        assertEquals(points, BackendGeometryMapper.decode(encoded))
        assertEquals(
            points,
            BackendGeometryMapper.decode(
                """
                [
                  {"latitude":60.1,"longitude":30.2},
                  {"latitude":60.3,"longitude":30.4}
                ]
                """.trimIndent()
            )
        )
    }

    @Test
    fun `forecast response maps backend status and marks missing values as partial`() {
        val bundle = WaypointForecastResponseDto(
            clientWaypointId = "wp-1",
            pointName = "Camp",
            latitude = 60.0,
            longitude = 30.0,
            estimatedArrivalTime = "2026-01-01T10:00:00Z",
            aggregatedForecast = BackendWeatherForecastDto(
                id = "wf-1",
                waypointId = "server-wp",
                forecastTime = "2026-01-01T10:00:00Z",
                temperatureC = 8.0,
                windSpeedMs = 13.0,
                windDirectionDeg = 180.4,
                precipitationProbabilityPct = 70,
                precipitationIntensityMmH = null,
                pressureHpa = null,
                sourceType = "AGGREGATED",
                sourceName = "Backend Aggregator",
                status = "ATTENTION",
                lastUpdated = "2026-01-01T09:00:00Z",
                requestedAt = "2026-01-01T09:00:00Z",
                lowTimeAccuracyFlag = true
            )
        ).toDomainBundle()

        val forecast = bundle.aggregatedForecast!!
        assertEquals("wp-1", bundle.waypointId)
        assertEquals("wp-1", forecast.waypointId)
        assertEquals(WeatherConditionStatus.ATTENTION, forecast.conditionStatus)
        assertEquals(180, forecast.windDirectionDeg)
        assertTrue(forecast.isPartialData)
        assertTrue(forecast.partialDataExplanation!!.contains("pressureHpa"))
        assertTrue(forecast.partialDataExplanation!!.contains("пониженной точностью"))
    }
}
