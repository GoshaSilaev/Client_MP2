package com.example.myapplication.domain.route

import com.example.myapplication.model.GeoPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object RouteDistanceCalculator {
    private const val EARTH_RADIUS_KM = 6371.0

    fun calculateTotalDistanceKm(points: List<GeoPoint>): Double {
        if (points.size < 2) return 0.0

        var distance = 0.0
        for (index in 0 until points.lastIndex) {
            distance += haversineKm(points[index], points[index + 1])
        }
        return distance
    }

    private fun haversineKm(start: GeoPoint, end: GeoPoint): Double {
        val lat1 = Math.toRadians(start.latitude)
        val lon1 = Math.toRadians(start.longitude)
        val lat2 = Math.toRadians(end.latitude)
        val lon2 = Math.toRadians(end.longitude)

        val dLat = lat2 - lat1
        val dLon = lon2 - lon1
        val hav = sin(dLat / 2).pow(2.0) +
            cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2.0)
        val centralAngle = 2 * atan2(sqrt(hav), sqrt(1 - hav))
        return EARTH_RADIUS_KM * centralAngle
    }
}
