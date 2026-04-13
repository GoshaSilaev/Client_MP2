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
    fun `invalid stored value falls back to auto`() {
        val mode = MockForecastMode.fromStorage("unknown")

        assertEquals(MockForecastMode.AUTO, mode)
    }
}
