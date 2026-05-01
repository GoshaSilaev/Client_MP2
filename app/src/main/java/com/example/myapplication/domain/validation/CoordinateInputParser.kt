package com.example.myapplication.domain.validation

import com.example.myapplication.model.GeoPoint

object CoordinateInputParser {

    fun geoPoint(
        latitudeRaw: String,
        longitudeRaw: String
    ): GeoPointValidationResult {
        val latitude = coordinate(
            raw = latitudeRaw,
            range = -90.0..90.0,
            numberError = "Введите число от -90 до 90",
            rangeError = "Широта должна быть в диапазоне -90..90"
        )
        val longitude = coordinate(
            raw = longitudeRaw,
            range = -180.0..180.0,
            numberError = "Введите число от -180 до 180",
            rangeError = "Долгота должна быть в диапазоне -180..180"
        )
        return GeoPointValidationResult(
            point = latitude.value?.let { lat ->
                longitude.value?.let { lon -> GeoPoint(lat, lon) }
            },
            latitudeError = latitude.error,
            longitudeError = longitude.error
        )
    }

    private fun coordinate(
        raw: String,
        range: ClosedFloatingPointRange<Double>,
        numberError: String,
        rangeError: String
    ): CoordinateValidationResult {
        val value = raw.trim().toDoubleOrNull()
            ?: return CoordinateValidationResult(error = numberError)
        if (value !in range) {
            return CoordinateValidationResult(error = rangeError)
        }
        return CoordinateValidationResult(value = value)
    }
}

data class GeoPointValidationResult(
    val point: GeoPoint?,
    val latitudeError: String? = null,
    val longitudeError: String? = null
)

private data class CoordinateValidationResult(
    val value: Double? = null,
    val error: String? = null
)
