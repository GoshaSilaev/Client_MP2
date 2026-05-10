package com.example.myapplication.data.weather.remote

import com.example.myapplication.data.remote.api.ForecastApi
import com.example.myapplication.data.remote.dto.BackendWeatherForecastDto
import com.example.myapplication.data.remote.dto.ForecastByWaypointsRequestDto
import com.example.myapplication.data.remote.dto.WaypointForecastResponseDto
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class BackendForecastDataSourceTest {

    @Test
    fun `requestForecastByWaypoints sends waypoint eta and maps response bundle`() = runTest {
        val api = FakeForecastApi()
        val dataSource = BackendForecastDataSource(api)

        val result = dataSource.requestForecastByWaypoints(
            listOf(
                Waypoint(
                    id = "wp-1",
                    routeId = "route-1",
                    latitude = 60.0,
                    longitude = 30.0,
                    pointName = "Camp",
                    estimatedArrivalTime = 1_767_261_600_000L,
                    estimatedDepartureTime = 1_767_290_400_000L,
                    orderIndex = 0
                )
            ),
            routeType = RouteType.WATER
        )

        assertEquals("WATER", api.lastRequest!!.routeType)
        assertEquals("wp-1", api.lastRequest!!.waypoints.first().clientWaypointId)
        assertEquals("2026-01-01T10:00:00.000Z", api.lastRequest!!.waypoints.first().estimatedArrivalTime)
        assertEquals("2026-01-01T18:00:00.000Z", api.lastRequest!!.waypoints.first().estimatedDepartureTime)
        assertEquals("wp-1", result.single().waypointId)
        assertEquals(WeatherConditionStatus.DANGEROUS, result.single().aggregatedForecast!!.conditionStatus)
    }

    private class FakeForecastApi : ForecastApi {
        var lastRequest: ForecastByWaypointsRequestDto? = null

        override suspend fun requestByWaypoints(
            request: ForecastByWaypointsRequestDto
        ): List<WaypointForecastResponseDto> {
            lastRequest = request
            return listOf(
                WaypointForecastResponseDto(
                    clientWaypointId = "wp-1",
                    pointName = "Camp",
                    latitude = 60.0,
                    longitude = 30.0,
                    estimatedArrivalTime = "2026-01-01T10:00:00Z",
                    aggregatedForecast = BackendWeatherForecastDto(
                        id = "wf-1",
                        waypointId = "wp-1",
                        forecastTime = "2026-01-01T10:00:00Z",
                        temperatureC = 4.0,
                        windSpeedMs = 19.0,
                        windDirectionDeg = 270.0,
                        precipitationProbabilityPct = 80,
                        precipitationIntensityMmH = 2.0,
                        pressureHpa = 1000.0,
                        sourceType = "AGGREGATED",
                        sourceName = "Backend Aggregator",
                        status = "DANGEROUS",
                        lastUpdated = "2026-01-01T09:00:00Z"
                    )
                )
            )
        }
    }
}
