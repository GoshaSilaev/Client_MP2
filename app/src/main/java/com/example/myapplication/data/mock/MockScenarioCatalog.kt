package com.example.myapplication.data.mock

import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.Waypoint

enum class MockForecastScenario {
    NORMAL,
    ATTENTION,
    DANGEROUS,
    MISSING_PARAMS,
    EMPTY,
    ERROR
}

data class MockForecastTemplate(
    val temperatureC: Double,
    val windSpeedMs: Double,
    val windDirectionDeg: Int,
    val precipitationProbabilityPct: Int,
    val precipitationIntensityMmH: Double?,
    val pressureHpa: Double
)

data class MockWaterForecastTemplate(
    val waveHeightM: Double,
    val wavePeriodSeconds: Double
)

object MockScenarioCatalog {

    private const val ROUTE_1 = "route-1"
    private const val ROUTE_2 = "route-2"
    private const val ROUTE_3 = "route-3"
    private val generatedWaypointIndexRegex = Regex(""".*-(\d+)-\d+$""")
    val demoRouteIds = setOf(ROUTE_1, ROUTE_2, ROUTE_3)
    val demoRouteNames = setOf(
        "Карельский трек",
        "Ладожский берег",
        "Тест прогноза"
    )

    val weatherSourceNames = listOf(
        "Open-Meteo",
        "MET Norway",
        "Visual Crossing"
    )

    fun seedRoutes(
        userId: String,
        now: Long
    ): MutableList<Route> {
        return mutableListOf(
            Route(
                id = ROUTE_1,
                userId = userId,
                routeName = "Карельский трек",
                geometry = listOf(
                    GeoPoint(61.7865, 34.3469),
                    GeoPoint(61.7921, 34.4022),
                    GeoPoint(61.8110, 34.4558)
                ),
                totalDistance = 12.7,
                routeType = RouteType.HIKING,
                createdAt = now - 7_200_000,
                updatedAt = now - 1_800_000
            ),
            Route(
                id = ROUTE_2,
                userId = userId,
                routeName = "Ладожский берег",
                geometry = listOf(
                    GeoPoint(61.0022, 30.1155),
                    GeoPoint(61.0140, 30.1751),
                    GeoPoint(61.0285, 30.2282)
                ),
                totalDistance = 8.3,
                routeType = RouteType.WATER,
                createdAt = now - 12_600_000,
                updatedAt = now - 5_400_000
            ),
            Route(
                id = ROUTE_3,
                userId = userId,
                routeName = "Тест прогноза",
                geometry = listOf(
                    GeoPoint(59.9343, 30.3351),
                    GeoPoint(59.9508, 30.3609),
                    GeoPoint(59.9662, 30.3846)
                ),
                totalDistance = 5.2,
                routeType = RouteType.HIKING,
                createdAt = now - 16_200_000,
                updatedAt = now - 10_800_000
            )
        )
    }

    fun seedWaypoints(
        routeId: String,
        now: Long
    ): MutableList<Waypoint> {
        return when (routeId) {
            ROUTE_1 -> mutableListOf(
                Waypoint(
                    id = "wp-route-1-normal-start",
                    routeId = routeId,
                    latitude = 61.7865,
                    longitude = 34.3469,
                    pointName = "Старт",
                    estimatedArrivalTime = now + 1_800_000,
                    orderIndex = 0
                ),
                Waypoint(
                    id = "wp-route-1-attention",
                    routeId = routeId,
                    latitude = 61.7921,
                    longitude = 34.4022,
                    pointName = "Смотровая точка",
                    estimatedArrivalTime = now + 7_200_000,
                    orderIndex = 1
                ),
                Waypoint(
                    id = "wp-route-1-normal-camp",
                    routeId = routeId,
                    latitude = 61.8110,
                    longitude = 34.4558,
                    pointName = "Лагерь",
                    estimatedArrivalTime = now + 12_600_000,
                    estimatedDepartureTime = now + 41_400_000,
                    orderIndex = 2
                )
            )

            ROUTE_2 -> mutableListOf(
                Waypoint(
                    id = "wp-route-2-normal",
                    routeId = routeId,
                    latitude = 61.0022,
                    longitude = 30.1155,
                    pointName = "Пирс",
                    estimatedArrivalTime = now + 2_400_000,
                    orderIndex = 0
                ),
                Waypoint(
                    id = "wp-route-2-attention",
                    routeId = routeId,
                    latitude = 61.0140,
                    longitude = 30.1751,
                    pointName = "Северный мыс",
                    estimatedArrivalTime = now + 8_100_000,
                    orderIndex = 1
                ),
                Waypoint(
                    id = "wp-route-2-dangerous",
                    routeId = routeId,
                    latitude = 61.0285,
                    longitude = 30.2282,
                    pointName = "Штормовая зона",
                    estimatedArrivalTime = now + 12_300_000,
                    orderIndex = 2
                )
            )

            ROUTE_3 -> mutableListOf(
                Waypoint(
                    id = "wp-route-3-normal-start",
                    routeId = routeId,
                    latitude = 59.9343,
                    longitude = 30.3351,
                    pointName = "Городской старт",
                    estimatedArrivalTime = now + 1_200_000,
                    orderIndex = 0
                ),
                Waypoint(
                    id = "wp-route-3-normal-park",
                    routeId = routeId,
                    latitude = 59.9508,
                    longitude = 30.3609,
                    pointName = "Парк",
                    estimatedArrivalTime = now + 4_800_000,
                    orderIndex = 1
                ),
                Waypoint(
                    id = "wp-route-3-normal-finish",
                    routeId = routeId,
                    latitude = 59.9662,
                    longitude = 30.3846,
                    pointName = "Финиш",
                    estimatedArrivalTime = now + 9_000_000,
                    orderIndex = 2
                )
            )

            else -> mutableListOf()
        }
    }

    fun isDemoRouteId(routeId: String): Boolean = routeId in demoRouteIds

    fun isDemoRouteName(routeName: String): Boolean = routeName in demoRouteNames

    fun scenarioForWaypointId(waypointId: String): MockForecastScenario {
        return when {
            waypointId.contains("dangerous", ignoreCase = true) -> MockForecastScenario.DANGEROUS
            waypointId.contains("attention", ignoreCase = true) -> MockForecastScenario.ATTENTION
            waypointId.contains("missing", ignoreCase = true) -> MockForecastScenario.MISSING_PARAMS
            waypointId.contains("empty", ignoreCase = true) -> MockForecastScenario.EMPTY
            waypointId.contains("error", ignoreCase = true) -> MockForecastScenario.ERROR
            else -> generatedRoutePointIndex(waypointId)?.toDemoScenario() ?: MockForecastScenario.NORMAL
        }
    }

    private fun generatedRoutePointIndex(waypointId: String): Int? {
        return generatedWaypointIndexRegex.matchEntire(waypointId)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
    }

    private fun Int.toDemoScenario(): MockForecastScenario {
        return when (this.mod(3)) {
            0 -> MockForecastScenario.NORMAL
            1 -> MockForecastScenario.ATTENTION
            else -> MockForecastScenario.DANGEROUS
        }
    }

    fun resolveScenario(
        waypointId: String,
        mode: MockForecastMode
    ): MockForecastScenario {
        return mode.toScenarioOverride() ?: scenarioForWaypointId(waypointId)
    }

    fun templateForScenario(scenario: MockForecastScenario): MockForecastTemplate {
        return when (scenario) {
            MockForecastScenario.NORMAL -> MockForecastTemplate(
                temperatureC = 14.0,
                windSpeedMs = 6.0,
                windDirectionDeg = 95,
                precipitationProbabilityPct = 30,
                precipitationIntensityMmH = 0.8,
                pressureHpa = 1015.0
            )

            MockForecastScenario.ATTENTION -> MockForecastTemplate(
                temperatureC = 11.0,
                windSpeedMs = 13.4,
                windDirectionDeg = 122,
                precipitationProbabilityPct = 76,
                precipitationIntensityMmH = 5.4,
                pressureHpa = 1008.0
            )

            MockForecastScenario.DANGEROUS -> MockForecastTemplate(
                temperatureC = 8.2,
                windSpeedMs = 19.3,
                windDirectionDeg = 146,
                precipitationProbabilityPct = 84,
                precipitationIntensityMmH = 18.5,
                pressureHpa = 998.0
            )

            MockForecastScenario.MISSING_PARAMS -> MockForecastTemplate(
                temperatureC = 9.0,
                windSpeedMs = 9.8,
                windDirectionDeg = 210,
                precipitationProbabilityPct = 66,
                precipitationIntensityMmH = null,
                pressureHpa = 1006.0
            )

            MockForecastScenario.EMPTY -> MockForecastTemplate(
                temperatureC = 0.0,
                windSpeedMs = 0.0,
                windDirectionDeg = 0,
                precipitationProbabilityPct = 0,
                precipitationIntensityMmH = null,
                pressureHpa = 1012.0
            )

            MockForecastScenario.ERROR -> MockForecastTemplate(
                temperatureC = 0.0,
                windSpeedMs = 0.0,
                windDirectionDeg = 0,
                precipitationProbabilityPct = 0,
                precipitationIntensityMmH = null,
                pressureHpa = 1012.0
            )
        }
    }

    fun waterTemplateForScenario(scenario: MockForecastScenario): MockWaterForecastTemplate {
        return when (scenario) {
            MockForecastScenario.NORMAL -> MockWaterForecastTemplate(
                waveHeightM = 0.5,
                wavePeriodSeconds = 3.4
            )

            MockForecastScenario.ATTENTION -> MockWaterForecastTemplate(
                waveHeightM = 1.3,
                wavePeriodSeconds = 4.7
            )

            MockForecastScenario.DANGEROUS -> MockWaterForecastTemplate(
                waveHeightM = 2.6,
                wavePeriodSeconds = 6.1
            )

            MockForecastScenario.MISSING_PARAMS -> MockWaterForecastTemplate(
                waveHeightM = 1.1,
                wavePeriodSeconds = 4.2
            )

            MockForecastScenario.EMPTY,
            MockForecastScenario.ERROR -> MockWaterForecastTemplate(
                waveHeightM = 0.0,
                wavePeriodSeconds = 0.0
            )
        }
    }
}
