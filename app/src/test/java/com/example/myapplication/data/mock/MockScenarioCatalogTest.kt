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
    fun `invalid stored value falls back to auto`() {
        val mode = MockForecastMode.fromStorage("unknown")

        assertEquals(MockForecastMode.AUTO, mode)
    }
}
