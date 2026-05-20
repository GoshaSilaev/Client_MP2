package com.example.myapplication.data.remote

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object BackendTime {
    private val formatterByThread = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
    }

    fun formatMillis(timestamp: Long): String {
        return formatter().format(Date(timestamp))
    }

    fun parseMillis(value: String): Long {
        return formatter().parse(normalizeFraction(value))?.time
            ?: throw IllegalArgumentException("Invalid backend instant: $value")
    }

    fun parseMillisOrNull(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching { parseMillis(value) }.getOrNull()
    }

    private fun normalizeFraction(value: String): String {
        val trimmed = value.trim()
        val dotIndex = trimmed.indexOf('.')
        if (dotIndex < 0) {
            return trimmed.removeSuffix("Z") + ".000Z"
        }
        val zIndex = trimmed.indexOf('Z', startIndex = dotIndex)
        if (zIndex < 0) return trimmed
        val fraction = trimmed.substring(dotIndex + 1, zIndex)
        val millis = fraction.take(3).padEnd(3, '0')
        return trimmed.substring(0, dotIndex + 1) + millis + trimmed.substring(zIndex)
    }

    private fun formatter(): SimpleDateFormat {
        return requireNotNull(formatterByThread.get())
    }
}
