package com.example.myapplication.data.mock

import org.junit.Assert.assertEquals
import org.junit.Test

class MockScenarioCatalogTest {

    @Test
    fun `auto mode keeps waypoint based scenario`() {
        val scenario = MockScenarioCatalog.resolveScenario(
            waypointId = "wp-route-2-dangerous",
            mode = MockForecastMode.AUTO
        )

        assertEquals(MockForecastScenario.DANGEROUS, scenario)
    }

    @Test
    fun `override mode replaces waypoint based scenario`() {
        val scenario = MockScenarioCatalog.resolveScenario(
            waypointId = "wp-route-2-dangerous",
            mode = MockForecastMode.NORMAL
        )

        assertEquals(MockForecastScenario.NORMAL, scenario)
    }

    @Test
    fun `auto mode rotates generated route points through demo scenarios`() {
        assertEquals(
            MockForecastScenario.NORMAL,
            MockScenarioCatalog.resolveScenario(
                waypointId = "wp-route-4-0-1800000000000",
                mode = MockForecastMode.AUTO
            )
        )
        assertEquals(
            MockForecastScenario.ATTENTION,
            MockScenarioCatalog.resolveScenario(
                waypointId = "wp-route-4-1-1800000000000",
                mode = MockForecastMode.AUTO
            )
        )
        assertEquals(
            MockForecastScenario.DANGEROUS,
            MockScenarioCatalog.resolveScenario(
                waypointId = "wp-route-4-2-1800000000000",
                mode = MockForecastMode.AUTO
            )
        )
    }

    @Test
    fun `seeded demo routes cover requested forecast variants`() {
        fun scenarios(routeId: String): List<MockForecastScenario> {
            return MockScenarioCatalog.seedWaypoints(routeId = routeId, now = 1_800_000_000_000L)
                .map { waypoint -> MockScenarioCatalog.scenarioForWaypointId(waypoint.id) }
        }

        assertEquals(
            listOf(
                MockForecastScenario.NORMAL,
                MockForecastScenario.ATTENTION,
                MockForecastScenario.NORMAL
            ),
            scenarios("route-1")
        )
        assertEquals(
            listOf(
                MockForecastScenario.NORMAL,
                MockForecastScenario.ATTENTION,
                MockForecastScenario.DANGEROUS
            ),
            scenarios("route-2")
        )
        assertEquals(
            listOf(
                MockForecastScenario.NORMAL,
                MockForecastScenario.NORMAL,
                MockForecastScenario.NORMAL
            ),
            scenarios("route-3")
        )
    }

    @Test
    fun `seeded demo routes include a stop duration`() {
        val waypoints = MockScenarioCatalog.seedWaypoints(
            routeId = "route-1",
            now = 1_800_000_000_000L
        )

        val camp = waypoints.first { waypoint -> waypoint.id == "wp-route-1-normal-camp" }
        assertEquals(1_800_012_600_000L, camp.estimatedArrivalTime)
        assertEquals(1_800_041_400_000L, camp.estimatedDepartureTime)
    }

    @Test
    fun `invalid stored value falls back to auto`() {
        val mode = MockForecastMode.fromStorage("unknown")

        assertEquals(MockForecastMode.AUTO, mode)
    }
}
