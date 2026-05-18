package com.example.myapplication.ui.components

import org.junit.Assert.assertTrue
import org.junit.Test

class OsmTileSourcesTest {

    @Test
    fun `route planner tile source allows offline bulk download`() {
        assertTrue(routePlannerTileSourceAcceptsBulkDownload())
    }
}
