package com.example.myapplication.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OsmTileSourcesTest {

    @Test
    fun `route planner tile source keeps standard interactive map tiles`() {
        assertEquals("Mapnik", RoutePlannerTileSource.name())
    }

    @Test
    fun `route planner offline tile source writes into standard map cache`() {
        assertEquals(RoutePlannerTileSource.name(), RoutePlannerOfflineTileSource.name())
        assertTrue(routePlannerOfflineTilesShareVisibleMapCache())
    }

    @Test
    fun `route planner offline tile source allows bulk download`() {
        assertTrue(routePlannerOfflineTileSourceAcceptsBulkDownload())
    }
}
