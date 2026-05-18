package com.example.myapplication.feature.map.offline

import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineZoomRangeTest {

    @Test
    fun `keeps valid zoom range`() {
        val range = normalizeOfflineZoomRange(minZoom = 8, maxZoom = 13)

        assertEquals(OfflineZoomRange(minZoom = 8, maxZoom = 13), range)
    }

    @Test
    fun `clamps zoom range to supported levels`() {
        val range = normalizeOfflineZoomRange(minZoom = 1, maxZoom = 24)

        assertEquals(OfflineZoomRange(minZoom = 4, maxZoom = 17), range)
    }

    @Test
    fun `sorts reversed zoom range`() {
        val range = normalizeOfflineZoomRange(minZoom = 16, maxZoom = 9)

        assertEquals(OfflineZoomRange(minZoom = 9, maxZoom = 16), range)
    }
}
