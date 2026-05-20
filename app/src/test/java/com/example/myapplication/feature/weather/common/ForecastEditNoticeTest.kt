package com.example.myapplication.feature.weather.common

import com.example.myapplication.model.Waypoint
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastEditNoticeTest {

    @Test
    fun `notice appears when route changed after forecast`() {
        val notice = forecastEditNotice(
            routeUpdatedAt = 20_000L,
            waypoint = waypoint(arrival = 10_000L),
            bundle = bundle(forecast(lastUpdated = 10_000L))
        )

        assertTrue(notice!!.routeChangedAfterForecast)
        assertTrue(!notice.timeChanged)
        assertTrue(notice.shortMessage.contains("маршрут или точка"))
    }

    @Test
    fun `notice appears when stored forecast window no longer matches waypoint time`() {
        val notice = forecastEditNotice(
            routeUpdatedAt = 10_000L,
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
    fun `notice is skipped when forecast is newer than route and times match`() {
        val notice = forecastEditNotice(
            routeUpdatedAt = 10_000L,
            waypoint = waypoint(arrival = 10_000L, departure = 20_000L),
            bundle = bundle(
                forecast(
                    forecastWindowStart = 10_000L,
                    forecastWindowEnd = 20_000L,
                    lastUpdated = 30_000L
                )
            )
        )

        assertNull(notice)
    }

    @Test
    fun `summary counts affected waypoints`() {
        val notices = listOf(
            ForecastEditNotice(
                waypointId = "wp-1",
                timeChanged = true,
                routeChangedAfterForecast = false,
                shortMessage = "short",
                detailMessage = "details"
            ),
            ForecastEditNotice(
                waypointId = "wp-2",
                timeChanged = false,
                routeChangedAfterForecast = true,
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
        arrival: Long? = null,
        departure: Long? = null
    ): Waypoint {
        return Waypoint(
            id = "wp-1",
            routeId = "route-1",
            latitude = 60.0,
            longitude = 30.0,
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
        forecastWindowStart: Long? = null,
        forecastWindowEnd: Long? = null,
        lastUpdated: Long
    ): WeatherForecast {
        return WeatherForecast(
            id = "wf-1",
            waypointId = "wp-1",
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
            conditionStatus = WeatherConditionStatus.FAVORABLE
        )
    }
}
