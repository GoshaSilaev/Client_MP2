package com.example.myapplication.data.backup

import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteBackupJsonCodecTest {

    @Test
    fun `encode and decode keep nested route data`() {
        val snapshot = RouteBackupSnapshot(
            exportedAt = 1_710_000_000_000,
            sourceUserId = "demo-user",
            routes = listOf(
                RouteBackupRoute(
                    route = Route(
                        id = "route-1",
                        userId = "demo-user",
                        routeName = "Карельский трек",
                        geometry = listOf(
                            GeoPoint(61.7865, 34.3469),
                            GeoPoint(61.7921, 34.4022)
                        ),
                        totalDistance = 12.7,
                        routeType = RouteType.WATER,
                        createdAt = 100,
                        updatedAt = 200
                    ),
                    waypoints = listOf(
                        RouteBackupWaypoint(
                            waypoint = Waypoint(
                                id = "wp-1",
                                routeId = "route-1",
                                latitude = 61.7865,
                                longitude = 34.3469,
                                pointName = "Старт",
                                estimatedArrivalTime = null,
                                orderIndex = 0
                            ),
                            forecasts = listOf(
                                WeatherForecast(
                                    id = "wf-1",
                                    waypointId = "wp-1",
                                    forecastTime = 300,
                                    temperatureC = 14.5,
                                    windSpeedMs = 7.2,
                                    windDirectionDeg = 120,
                                    precipitationProbabilityPct = 32,
                                    precipitationIntensityMmH = null,
                                    pressureHpa = 1012.3,
                                    waveHeightM = 1.1,
                                    wavePeriodSeconds = 4.2,
                                    sourceType = "AGGREGATED",
                                    sourceName = "Mock Aggregator",
                                    lastUpdated = 250,
                                    conditionStatus = WeatherConditionStatus.FAVORABLE,
                                    statusExplanation = "Mock API: Благоприятно.",
                                    isPartialData = true,
                                    partialDataExplanation = "Часть источников не вернула: интенсивность осадков."
                                )
                            )
                        )
                    )
                )
            )
        )

        val decoded = RouteBackupJsonCodec.decode(RouteBackupJsonCodec.encode(snapshot))

        assertEquals(snapshot.version, decoded.version)
        assertEquals(snapshot.exportedAt, decoded.exportedAt)
        assertEquals(snapshot.sourceUserId, decoded.sourceUserId)
        assertEquals(1, decoded.routes.size)
        assertEquals(RouteType.WATER, decoded.routes.first().route.routeType)
        assertEquals(2, decoded.routes.first().route.geometry.size)
        assertNull(decoded.routes.first().waypoints.first().waypoint.estimatedArrivalTime)
        assertEquals(
            WeatherConditionStatus.FAVORABLE,
            decoded.routes.first().waypoints.first().forecasts.first().conditionStatus
        )
        assertNull(decoded.routes.first().waypoints.first().forecasts.first().precipitationIntensityMmH)
        assertEquals(1.1, decoded.routes.first().waypoints.first().forecasts.first().waveHeightM!!, 0.0)
        assertEquals(4.2, decoded.routes.first().waypoints.first().forecasts.first().wavePeriodSeconds!!, 0.0)
        assertEquals(
            "Mock API: Благоприятно.",
            decoded.routes.first().waypoints.first().forecasts.first().statusExplanation
        )
        assertEquals(
            true,
            decoded.routes.first().waypoints.first().forecasts.first().isPartialData
        )
        assertEquals(
            "Часть источников не вернула: интенсивность осадков.",
            decoded.routes.first().waypoints.first().forecasts.first().partialDataExplanation
        )
    }

    @Test
    fun `encode and decode keep nullable core weather fields`() {
        val forecast = WeatherForecast(
            id = "wf-null",
            waypointId = "wp-1",
            forecastTime = 300,
            temperatureC = null,
            windSpeedMs = null,
            windDirectionDeg = null,
            precipitationProbabilityPct = null,
            precipitationIntensityMmH = null,
            pressureHpa = null,
            sourceType = "AGGREGATED",
            sourceName = null,
            lastUpdated = 250,
            conditionStatus = WeatherConditionStatus.FAVORABLE,
            isPartialData = true
        )
        val snapshot = RouteBackupSnapshot(
            exportedAt = 1,
            sourceUserId = "user-1",
            routes = listOf(
                RouteBackupRoute(
                    route = Route(
                        id = "route-1",
                        userId = "user-1",
                        routeName = "Route",
                        createdAt = 1,
                        updatedAt = 1
                    ),
                    waypoints = listOf(
                        RouteBackupWaypoint(
                            waypoint = Waypoint(
                                id = "wp-1",
                                routeId = "route-1",
                                latitude = 60.0,
                                longitude = 30.0,
                                pointName = "Camp",
                                orderIndex = 0
                            ),
                            forecasts = listOf(forecast)
                        )
                    )
                )
            )
        )

        val decodedForecast = RouteBackupJsonCodec.decode(RouteBackupJsonCodec.encode(snapshot))
            .routes.single()
            .waypoints.single()
            .forecasts.single()

        assertNull(decodedForecast.temperatureC)
        assertNull(decodedForecast.windSpeedMs)
        assertNull(decodedForecast.windDirectionDeg)
        assertNull(decodedForecast.precipitationProbabilityPct)
        assertNull(decodedForecast.pressureHpa)
    }
}
