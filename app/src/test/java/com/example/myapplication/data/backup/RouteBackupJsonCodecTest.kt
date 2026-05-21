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
                        updatedAt = 200,
                        syncClientId = "route-sync-route-1"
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
                                estimatedDepartureTime = 450,
                                orderIndex = 0
                            ),
                            forecasts = listOf(
                                WeatherForecast(
                                    id = "wf-1",
                                    waypointId = "wp-1",
                                    forecastTime = 300,
                                    forecastWindowStart = 300,
                                    forecastWindowEnd = 450,
                                    worstForecastTime = 360,
                                    temperatureC = 14.5,
                                    temperatureMinC = 12.0,
                                    temperatureMaxC = 16.0,
                                    windSpeedMs = 7.2,
                                    windSpeedMinMs = 4.0,
                                    windSpeedMaxMs = 13.0,
                                    windDirectionDeg = 120,
                                    precipitationProbabilityPct = 32,
                                    precipitationProbabilityMaxPct = 80,
                                    precipitationIntensityMmH = null,
                                    precipitationIntensityMaxMmH = 2.1,
                                    pressureHpa = 1012.3,
                                    waveHeightM = 1.1,
                                    wavePeriodSeconds = 4.2,
                                    sourceType = "AGGREGATED",
                                    sourceName = "Демо-агрегатор",
                                    lastUpdated = 250,
                                    conditionStatus = WeatherConditionStatus.FAVORABLE,
                                    statusExplanation = "Демо API: Благоприятно.",
                                    isPartialData = true,
                                    partialDataExplanation = "Часть источников не вернула: интенсивность осадков.",
                                    coverageWarning = "Прогноз покрывает не весь диапазон."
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
        assertEquals("route-sync-route-1", decoded.routes.first().route.syncClientId)
        assertEquals(2, decoded.routes.first().route.geometry.size)
        assertNull(decoded.routes.first().waypoints.first().waypoint.estimatedArrivalTime)
        assertEquals(450L, decoded.routes.first().waypoints.first().waypoint.estimatedDepartureTime)
        assertEquals(
            WeatherConditionStatus.FAVORABLE,
            decoded.routes.first().waypoints.first().forecasts.first().conditionStatus
        )
        assertEquals(450L, decoded.routes.first().waypoints.first().forecasts.first().forecastWindowEnd)
        assertEquals(16.0, decoded.routes.first().waypoints.first().forecasts.first().temperatureMaxC!!, 0.0)
        assertEquals(13.0, decoded.routes.first().waypoints.first().forecasts.first().windSpeedMaxMs!!, 0.0)
        assertEquals(80, decoded.routes.first().waypoints.first().forecasts.first().precipitationProbabilityMaxPct)
        assertNull(decoded.routes.first().waypoints.first().forecasts.first().precipitationIntensityMmH)
        assertEquals(1.1, decoded.routes.first().waypoints.first().forecasts.first().waveHeightM!!, 0.0)
        assertEquals(4.2, decoded.routes.first().waypoints.first().forecasts.first().wavePeriodSeconds!!, 0.0)
        assertEquals(
            "Демо API: Благоприятно.",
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
