package com.example.myapplication.ui.components

import com.example.myapplication.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class OsmRouteMapContinuationTest {

    @Test
    fun `buildUserContinuation projects user to nearest route segment`() {
        val route = listOf(
            GeoPoint(60.0, 30.0),
            GeoPoint(60.0, 31.0),
            GeoPoint(61.0, 31.0)
        )
        val continuation = buildUserContinuation(
            userLocation = GeoPoint(60.1, 30.5),
            routeGeometry = route
        )

        assertEquals(4, continuation.size)
        assertEquals(60.1, continuation[0].latitude, 0.000001)
        assertEquals(30.5, continuation[0].longitude, 0.000001)
        assertEquals(60.0, continuation[1].latitude, 0.000001)
        assertEquals(30.5, continuation[1].longitude, 0.000001)
        assertEquals(route[1], continuation[2])
        assertEquals(route.last(), continuation.last())
    }

    @Test
    fun `buildUserContinuation returns empty list without user location`() {
        val continuation = buildUserContinuation(
            userLocation = null,
            routeGeometry = listOf(GeoPoint(60.0, 30.0))
        )

        assertEquals(emptyList<GeoPoint>(), continuation)
    }
}
