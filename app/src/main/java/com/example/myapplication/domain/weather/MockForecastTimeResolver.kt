package com.example.myapplication.domain.weather

data class MockForecastTimeResolution(
    val forecastTime: Long,
    val message: String? = null
)

object MockForecastTimeResolver {
    private const val HOUR_MS = 60 * 60 * 1000L
    private const val DEFAULT_LEAD_MS = 3 * HOUR_MS
    private const val MAX_HORIZON_MS = 72 * HOUR_MS

    fun resolve(
        now: Long,
        estimatedArrivalTime: Long?
    ): MockForecastTimeResolution {
        if (estimatedArrivalTime == null) {
            return MockForecastTimeResolution(
                forecastTime = alignToNextHour(now + DEFAULT_LEAD_MS),
                message = "ETA не задано. Показано ближайшее доступное mock-окно прогноза."
            )
        }

        if (estimatedArrivalTime <= now) {
            return MockForecastTimeResolution(
                forecastTime = alignToNextHour(now + DEFAULT_LEAD_MS),
                message = "ETA уже в прошлом. Показано ближайшее доступное mock-окно прогноза."
            )
        }

        if (estimatedArrivalTime > now + MAX_HORIZON_MS) {
            return MockForecastTimeResolution(
                forecastTime = alignToNextHour(now + MAX_HORIZON_MS),
                message = "ETA дальше 72 часов. Показана граница доступного mock-окна прогноза."
            )
        }

        return MockForecastTimeResolution(
            forecastTime = alignToNextHour(estimatedArrivalTime)
        )
    }

    private fun alignToNextHour(timestamp: Long): Long {
        val remainder = timestamp % HOUR_MS
        return if (remainder == 0L) {
            timestamp
        } else {
            timestamp - remainder + HOUR_MS
        }
    }
}
