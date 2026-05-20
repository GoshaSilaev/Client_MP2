package com.example.myapplication.feature.weather.common

import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastEditNoticeTest {

    @Test
    fun `notice appears when location no longer matches requested waypoint`() {
        val notice = forecastEditNotice(
            waypoint = waypoint(latitude = 60.01, longitude = 30.0, arrival = 10_000L),
            bundle = bundle(
                forecast(
                    requestedLatitude = 60.0,
                    requestedLongitude = 30.0,
                    requestedArrivalTime = 10_000L,
                    lastUpdated = 10_000L
                )
            )
        )

        assertTrue(notice!!.locationChanged)
        assertTrue(!notice.timeChanged)
        assertTrue(notice.shortMessage.contains("место остановки"))
    }

    @Test
    fun `notice appears when stored forecast window no longer matches waypoint time`() {
        val notice = forecastEditNotice(
            waypoint = waypoint(arrival = 130_000L, departure = 160_000L),
            bundle = bundle(
                forecast(
                    forecastWindowStart = 10_000L,
                    forecastWindowEnd = 20_000L,
                    lastUpdated = 15_000L
                )
            )
        )

        assertTrue(notice!!.timeChanged)
        assertTrue(notice.detailMessage.contains("время прохождения"))
    }

    @Test
    fun `notice is skipped when requested waypoint data matches`() {
        val notice = forecastEditNotice(
            routeType = RouteType.HIKING,
            waypoint = waypoint(latitude = 60.0, longitude = 30.0, arrival = 10_000L, departure = 20_000L),
            bundle = bundle(
                forecast(
                    requestedLatitude = 60.0,
                    requestedLongitude = 30.0,
                    requestedArrivalTime = 10_000L,
                    requestedDepartureTime = 20_000L,
                    requestedRouteType = RouteType.HIKING,
                    lastUpdated = 30_000L
                )
            )
        )

        assertNull(notice)
    }

    @Test
    fun `notice appears when route type no longer matches forecast request`() {
        val notice = forecastEditNotice(
            routeType = RouteType.WATER,
            waypoint = waypoint(latitude = 60.0, longitude = 30.0, arrival = 10_000L),
            bundle = bundle(
                forecast(
                    requestedLatitude = 60.0,
                    requestedLongitude = 30.0,
                    requestedArrivalTime = 10_000L,
                    requestedRouteType = RouteType.HIKING,
                    lastUpdated = 30_000L
                )
            )
        )

        assertTrue(notice!!.routeTypeChanged)
        assertTrue(notice.shortMessage.contains("тип маршрута"))
    }

    @Test
    fun `only edited waypoint gets notice when one point changed`() {
        val notices = listOf(
            waypoint(id = "wp-1", latitude = 60.01, longitude = 30.0, arrival = 10_000L) to
                bundle(
                    forecast(
                        waypointId = "wp-1",
                        requestedLatitude = 60.0,
                        requestedLongitude = 30.0,
                        requestedArrivalTime = 10_000L,
                        lastUpdated = 30_000L
                    )
                ),
            waypoint(id = "wp-2", latitude = 61.0, longitude = 31.0, arrival = 20_000L) to
                bundle(
                    forecast(
                        waypointId = "wp-2",
                        requestedLatitude = 61.0,
                        requestedLongitude = 31.0,
                        requestedArrivalTime = 20_000L,
                        lastUpdated = 30_000L
                    )
                )
        ).mapNotNull { (waypoint, bundle) ->
            forecastEditNotice(
                routeType = RouteType.HIKING,
                waypoint = waypoint,
                bundle = bundle
            )
        }

        assertEquals(listOf("wp-1"), notices.map { notice -> notice.waypointId })
    }

    @Test
    fun `notice is skipped for old forecasts without requested point snapshot`() {
        val notice = forecastEditNotice(
            waypoint = waypoint(latitude = 60.01, longitude = 30.0, arrival = 10_000L),
            bundle = bundle(forecast(lastUpdated = 10_000L))
        )

        assertNull(notice)
    }

    @Test
    fun `summary counts affected waypoints`() {
        val notices = listOf(
            ForecastEditNotice(
                waypointId = "wp-1",
                timeChanged = true,
                locationChanged = false,
                shortMessage = "short",
                detailMessage = "details"
            ),
            ForecastEditNotice(
                waypointId = "wp-2",
                timeChanged = false,
                locationChanged = true,
                shortMessage = "short",
                detailMessage = "details"
            )
        )

        val summary = forecastEditSummary(notices)

        assertEquals(
            "Внимание: у 2 остановок прогноз может быть неактуален после правок. " +
                "У 1 остановки изменено время прохождения.",
            summary
        )
    }

    private fun waypoint(
        id: String = "wp-1",
        latitude: Double = 60.0,
        longitude: Double = 30.0,
        arrival: Long? = null,
        departure: Long? = null
    ): Waypoint {
        return Waypoint(
            id = id,
            routeId = "route-1",
            latitude = latitude,
            longitude = longitude,
            pointName = "Точка",
            estimatedArrivalTime = arrival,
            estimatedDepartureTime = departure,
            orderIndex = 0
        )
    }

    private fun bundle(forecast: WeatherForecast): WaypointForecastBundle {
        return WaypointForecastBundle(
            waypointId = forecast.waypointId,
            sourceForecasts = emptyList(),
            aggregatedForecast = forecast
        )
    }

    private fun forecast(
        waypointId: String = "wp-1",
        forecastWindowStart: Long? = null,
        forecastWindowEnd: Long? = null,
        requestedLatitude: Double? = null,
        requestedLongitude: Double? = null,
        requestedArrivalTime: Long? = null,
        requestedDepartureTime: Long? = null,
        requestedRouteType: RouteType? = null,
        lastUpdated: Long
    ): WeatherForecast {
        return WeatherForecast(
            id = "wf-1",
            waypointId = waypointId,
            forecastTime = forecastWindowStart ?: 10_000L,
            forecastWindowStart = forecastWindowStart,
            forecastWindowEnd = forecastWindowEnd,
            temperatureC = 10.0,
            windSpeedMs = 5.0,
            windDirectionDeg = 90,
            precipitationProbabilityPct = 10,
            precipitationIntensityMmH = 0.0,
            pressureHpa = 1010.0,
            sourceType = "AGGREGATED",
            sourceName = "Тест",
            lastUpdated = lastUpdated,
            conditionStatus = WeatherConditionStatus.FAVORABLE,
            requestedLatitude = requestedLatitude,
            requestedLongitude = requestedLongitude,
            requestedArrivalTime = requestedArrivalTime,
            requestedDepartureTime = requestedDepartureTime,
            requestedRouteType = requestedRouteType
        )
    }
}
