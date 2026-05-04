package com.example.myapplication.ui.format

import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import java.text.DateFormat
import java.util.Date
import java.util.Locale

fun formatTimestamp(timestamp: Long): String {
    return DateFormat.getDateTimeInstance(
        DateFormat.SHORT,
        DateFormat.SHORT
    ).format(Date(timestamp))
}

fun formatTimestampOrDash(timestamp: Long?): String {
    return timestamp?.let(::formatTimestamp) ?: "Не указано"
}

fun formatTimestampRangeOrDash(start: Long?, end: Long?): String {
    val startText = formatTimestampOrDash(start)
    return if (start == null || end == null || end <= start) {
        startText
    } else {
        "$startText - ${formatTimestamp(end)}"
    }
}

fun formatCoordinate(value: Double, digits: Int = 4): String {
    return "%.${digits}f".format(Locale.US, value)
}

fun formatGeoPoint(point: GeoPoint, digits: Int = 4): String {
    return "${formatCoordinate(point.latitude, digits)} / ${formatCoordinate(point.longitude, digits)}"
}

fun formatDistanceKm(distanceKm: Double, digits: Int = 1): String {
    return "%.${digits}f км".format(Locale.US, distanceKm)
}

fun formatTemperature(valueC: Double?, useImperialUnits: Boolean): String {
    if (valueC == null) return "Нет данных"
    return if (useImperialUnits) {
        "%.1f °F".format(Locale.US, valueC * 9.0 / 5.0 + 32.0)
    } else {
        "%.1f °C".format(Locale.US, valueC)
    }
}

fun formatTemperatureRange(
    minC: Double?,
    maxC: Double?,
    fallbackC: Double?,
    useImperialUnits: Boolean
): String {
    if (minC == null || maxC == null || minC == maxC) {
        return formatTemperature(fallbackC ?: minC ?: maxC, useImperialUnits)
    }
    return "${formatTemperature(minC, useImperialUnits)} - ${formatTemperature(maxC, useImperialUnits)}"
}

fun formatWindSpeed(valueMs: Double?, useImperialUnits: Boolean): String {
    if (valueMs == null) return "Нет данных"
    return if (useImperialUnits) {
        "%.1f mph".format(Locale.US, valueMs * 2.2369362921)
    } else {
        "%.1f м/с".format(Locale.US, valueMs)
    }
}

fun formatWindSpeedRange(
    minMs: Double?,
    maxMs: Double?,
    fallbackMs: Double?,
    useImperialUnits: Boolean
): String {
    if (minMs == null || maxMs == null || minMs == maxMs) {
        return formatWindSpeed(fallbackMs ?: minMs ?: maxMs, useImperialUnits)
    }
    return "${formatWindSpeed(minMs, useImperialUnits)} - ${formatWindSpeed(maxMs, useImperialUnits)}"
}

fun formatPrecipitationIntensity(valueMmH: Double?, useImperialUnits: Boolean): String {
    return when {
        valueMmH == null -> "Нет данных"
        useImperialUnits -> "%.2f in/h".format(Locale.US, valueMmH / 25.4)
        else -> "%.1f мм/ч".format(Locale.US, valueMmH)
    }
}

fun formatPressure(valueHpa: Double?): String {
    return valueHpa?.let { "%.0f гПа".format(Locale.US, it) } ?: "Нет данных"
}

fun formatPercent(value: Int?): String {
    return value?.let { "$it%" } ?: "Нет данных"
}

fun formatWaveHeight(valueM: Double?, useImperialUnits: Boolean): String {
    return when {
        valueM == null -> "Нет данных"
        useImperialUnits -> "%.1f ft".format(Locale.US, valueM * 3.280839895)
        else -> "%.1f м".format(Locale.US, valueM)
    }
}

fun formatWavePeriod(valueSeconds: Double?): String {
    return valueSeconds?.let { value ->
        "%.1f с".format(Locale.US, value)
    } ?: "Нет данных"
}

fun RouteType.displayLabel(): String {
    return when (this) {
        RouteType.HIKING -> "Пеший / автономный"
        RouteType.WATER -> "Водный"
    }
}

fun WeatherConditionStatus.displayLabel(): String {
    return when (this) {
        WeatherConditionStatus.FAVORABLE -> "Благоприятно"
        WeatherConditionStatus.ATTENTION -> "Нужно внимание"
        WeatherConditionStatus.DANGEROUS -> "Опасно"
    }
}
