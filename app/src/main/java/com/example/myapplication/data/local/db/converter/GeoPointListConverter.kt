package com.example.myapplication.data.local.db.converter

import androidx.room.TypeConverter
import com.example.myapplication.model.GeoPoint

class GeoPointListConverter {

    @TypeConverter
    fun fromGeoPoints(value: List<GeoPoint>): String {
        if (value.isEmpty()) return ""
        return value.joinToString(separator = "|") { point ->
            "${point.latitude},${point.longitude}"
        }
    }

    @TypeConverter
    fun toGeoPoints(value: String): List<GeoPoint> {
        if (value.isBlank()) return emptyList()
        return value
            .split("|")
            .mapNotNull { token ->
                val parts = token.split(",")
                if (parts.size != 2) return@mapNotNull null
                val latitude = parts[0].toDoubleOrNull()
                val longitude = parts[1].toDoubleOrNull()
                if (latitude == null || longitude == null) null else GeoPoint(latitude, longitude)
            }
    }
}
