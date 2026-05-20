package com.example.myapplication.data.remote

import com.example.myapplication.data.remote.dto.BackendWeatherForecastDto
import com.example.myapplication.data.remote.dto.WaypointForecastResponseDto
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.RouteType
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
            estimatedDepartureTime = "2026-01-01T18:00:00Z",
            coverageWarning = "Прогноз заканчивается раньше конца стоянки.",
            aggregatedForecast = BackendWeatherForecastDto(
                id = "wf-1",
                waypointId = "server-wp",
                forecastTime = "2026-01-01T10:00:00Z",
                forecastWindowStart = "2026-01-01T10:00:00Z",
                forecastWindowEnd = "2026-01-01T18:00:00Z",
                worstForecastTime = "2026-01-01T15:00:00Z",
                temperatureC = 8.0,
                temperatureMinC = 4.0,
                temperatureMaxC = 9.0,
                windSpeedMs = 13.0,
                windSpeedMinMs = 6.0,
                windSpeedMaxMs = 18.0,
                windDirectionDeg = 180.4,
                precipitationProbabilityPct = 70,
                precipitationProbabilityMaxPct = 82,
                precipitationIntensityMmH = null,
                precipitationIntensityMaxMmH = 1.5,
                pressureHpa = null,
                waveHeightM = 0.8,
                waveHeightMaxM = 1.4,
                wavePeriodSeconds = 3.0,
                wavePeriodMaxSeconds = 4.6,
                sourceType = "AGGREGATED",
                sourceName = "Backend Aggregator",
                status = "ATTENTION",
                lastUpdated = "2026-01-01T09:00:00Z",
                requestedAt = "2026-01-01T09:00:00Z",
                lowTimeAccuracyFlag = true,
                coverageWarning = "Прогноз заканчивается раньше конца стоянки."
            )
        ).toDomainBundle(routeType = RouteType.WATER)

        val forecast = bundle.aggregatedForecast!!
        assertEquals("wp-1", bundle.waypointId)
        assertEquals("wp-1", forecast.waypointId)
        assertEquals(WeatherConditionStatus.ATTENTION, forecast.conditionStatus)
        assertEquals(180, forecast.windDirectionDeg)
        assertEquals(1_767_261_600_000L, forecast.forecastWindowStart)
        assertEquals(1_767_290_400_000L, forecast.forecastWindowEnd)
        assertEquals(1_767_279_600_000L, forecast.worstForecastTime)
        assertEquals(4.0, forecast.temperatureMinC!!, 0.0)
        assertEquals(9.0, forecast.temperatureMaxC!!, 0.0)
        assertEquals(18.0, forecast.windSpeedMaxMs!!, 0.0)
        assertEquals(82, forecast.precipitationProbabilityMaxPct)
        assertEquals(1.4, forecast.waveHeightM!!, 0.0)
        assertEquals(4.6, forecast.wavePeriodSeconds!!, 0.0)
        assertEquals(60.0, forecast.requestedLatitude!!, 0.0)
        assertEquals(30.0, forecast.requestedLongitude!!, 0.0)
        assertEquals(1_767_261_600_000L, forecast.requestedArrivalTime)
        assertEquals(1_767_290_400_000L, forecast.requestedDepartureTime)
        assertEquals(RouteType.WATER, forecast.requestedRouteType)
        val partialDataExplanation = forecast.partialDataExplanation.orEmpty()
        assertTrue(forecast.isPartialData)
        assertTrue(partialDataExplanation.contains("давление"))
        assertTrue(partialDataExplanation.contains("раньше конца"))
        assertTrue(partialDataExplanation.contains("пониженной точностью"))
    }
}
