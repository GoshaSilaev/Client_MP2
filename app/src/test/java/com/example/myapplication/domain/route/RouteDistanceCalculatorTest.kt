package com.example.myapplication.domain.route

import com.example.myapplication.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteDistanceCalculatorTest {

    @Test
    fun `returns zero for empty route`() {
        assertEquals(0.0, RouteDistanceCalculator.calculateTotalDistanceKm(emptyList()), 0.0)
    }

    @Test
    fun `returns zero for single point`() {
        val points = listOf(GeoPoint(latitude = 61.7865, longitude = 34.3469))

        assertEquals(0.0, RouteDistanceCalculator.calculateTotalDistanceKm(points), 0.0)
    }

    @Test
    fun `calculates expected distance for one degree longitude at equator`() {
        val points = listOf(
            GeoPoint(latitude = 0.0, longitude = 0.0),
            GeoPoint(latitude = 0.0, longitude = 1.0)
        )

        val distance = RouteDistanceCalculator.calculateTotalDistanceKm(points)

        assertEquals(111.19, distance, 0.5)
    }

    @Test
    fun `sums multiple route segments`() {
        val points = listOf(
            GeoPoint(latitude = 0.0, longitude = 0.0),
            GeoPoint(latitude = 0.0, longitude = 1.0),
            GeoPoint(latitude = 1.0, longitude = 1.0)
        )

        val distance = RouteDistanceCalculator.calculateTotalDistanceKm(points)

        assertTrue(distance > 220.0)
        assertTrue(distance < 223.0)
    }
}
