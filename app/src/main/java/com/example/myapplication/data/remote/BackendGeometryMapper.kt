package com.example.myapplication.data.remote

import com.example.myapplication.data.local.db.converter.GeoPointListConverter
import com.example.myapplication.model.GeoPoint
import org.json.JSONArray
import org.json.JSONObject

object BackendGeometryMapper {
    private val converter = GeoPointListConverter()

    fun encode(points: List<GeoPoint>): String {
        return converter.fromGeoPoints(points)
    }

    fun decode(raw: String?): List<GeoPoint> {
        if (raw.isNullOrBlank()) return emptyList()
        return if (raw.trimStart().startsWith("[")) {
            decodeJsonArray(raw)
        } else {
            converter.toGeoPoints(raw)
        }
    }

    private fun decodeJsonArray(raw: String): List<GeoPoint> {
        val array = JSONArray(raw)
        return List(array.length()) { index ->
            val item = array.get(index)
            when (item) {
                is JSONObject -> GeoPoint(
                    latitude = item.getDouble("latitude"),
                    longitude = item.getDouble("longitude")
                )
                is JSONArray -> GeoPoint(
                    latitude = item.getDouble(0),
                    longitude = item.getDouble(1)
                )
                else -> null
            }
        }.filterNotNull()
    }
}
