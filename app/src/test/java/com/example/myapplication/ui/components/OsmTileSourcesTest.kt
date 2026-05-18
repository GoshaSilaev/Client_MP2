package com.example.myapplication.ui.components

import org.junit.Assert.assertTrue
import org.junit.Test

class OsmTileSourcesTest {

    @Test
    fun `route planner offline tile source allows bulk download`() {
        assertTrue(routePlannerOfflineTileSourceAcceptsBulkDownload())
    }
}
