package com.example.myapplication.data.weather

import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.model.WeatherStatus
import kotlinx.coroutines.delay
import kotlin.random.Random

class FakeWeatherRepository : WeatherRepository {

    private val weatherCache = mutableMapOf<String, WeatherForecast>()

    override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? {
        delay(850)

        if (waypointId.contains("error")) {
            throw IllegalStateException("Mock ошибка загрузки прогноза")
        }
        if (waypointId.contains("empty")) {
            return null
        }

        val cached = weatherCache[waypointId]
        if (cached != null) return cached.copy(lastUpdated = System.currentTimeMillis())

        val now = System.currentTimeMillis()
        val status = randomStatus()
        val forecast = WeatherForecast(
            id = "wf-$waypointId",
            waypointId = waypointId,
            forecastTime = now + Random.nextLong(1_800_000, 14_400_000),
            temperatureC = Random.nextDouble(-4.0, 24.0),
            windSpeedMs = Random.nextDouble(1.0, 14.0),
            windDirectionDeg = Random.nextInt(0, 360),
            precipitationProbabilityPct = Random.nextInt(5, 95),
            precipitationIntensityMmH = Random.nextDouble(0.0, 6.2),
            pressure = Random.nextDouble(735.0, 770.0),
            sourceType = "mock",
            sourceName = "DemoWeatherEngine",
            lastUpdated = now,
            status = status
        )
        weatherCache[waypointId] = forecast
        return forecast
    }

    private fun randomStatus(): WeatherStatus {
        val value = Random.nextInt(100)
        return when {
            value < 60 -> WeatherStatus.FAVORABLE
            value < 85 -> WeatherStatus.ATTENTION
            else -> WeatherStatus.DANGEROUS
        }
    }
}
