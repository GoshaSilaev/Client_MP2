package com.example.myapplication.ui.format

import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val RussianLocale = Locale.forLanguageTag("ru-RU")
private val TimestampFormatter: ThreadLocal<DateFormat> = ThreadLocal.withInitial {
    DateFormat.getDateTimeInstance(
        DateFormat.SHORT,
        DateFormat.SHORT,
        RussianLocale
    )
}
private val TimestampDate: ThreadLocal<Date> = ThreadLocal.withInitial { Date(0L) }

fun formatTimestamp(timestamp: Long): String {
    val date = TimestampDate.get()!!.apply {
        time = timestamp
    }
    return TimestampFormatter.get()!!.format(date)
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

fun formatTemperature(valueC: Double?): String {
    if (valueC == null) return "Нет данных"
    return "%.1f °C".format(RussianLocale, valueC)
}

fun formatTemperatureRange(
    minC: Double?,
    maxC: Double?,
    fallbackC: Double?
): String {
    if (minC == null || maxC == null || minC == maxC) {
        return formatTemperature(fallbackC ?: minC ?: maxC)
    }
    return "${formatTemperature(minC)} - ${formatTemperature(maxC)}"
}

fun formatWindSpeed(valueMs: Double?): String {
    if (valueMs == null) return "Нет данных"
    return "%.1f м/с".format(RussianLocale, valueMs)
}

fun formatWindSpeedRange(
    minMs: Double?,
    maxMs: Double?,
    fallbackMs: Double?
): String {
    if (minMs == null || maxMs == null || minMs == maxMs) {
        return formatWindSpeed(fallbackMs ?: minMs ?: maxMs)
    }
    return "${formatWindSpeed(minMs)} - ${formatWindSpeed(maxMs)}"
}

fun formatPrecipitationIntensity(valueMmH: Double?): String {
    return valueMmH?.let { "%.1f мм/ч".format(RussianLocale, it) } ?: "Нет данных"
}

fun formatPressure(valueHpa: Double?): String {
    return valueHpa?.let { "%.0f мм рт. ст.".format(RussianLocale, it * 0.750061683) } ?: "Нет данных"
}

fun formatPercent(value: Int?): String {
    return value?.let { "$it%" } ?: "Нет данных"
}

fun formatWaveHeight(valueM: Double?): String {
    return valueM?.let { "%.1f м".format(RussianLocale, it) } ?: "Нет данных"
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
