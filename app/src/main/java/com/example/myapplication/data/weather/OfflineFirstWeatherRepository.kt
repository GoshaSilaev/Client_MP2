package com.example.myapplication.data.weather

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.remote.OpenMeteoApi
import com.example.myapplication.domain.weather.WeatherConditionEvaluator
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast
import java.util.UUID

class OfflineFirstWeatherRepository(
    private val openMeteoApi: OpenMeteoApi,
    private val routeDao: RouteDao,
    private val waypointDao: WaypointDao,
    private val weatherForecastDao: WeatherForecastDao
) : WeatherRepository {

    override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? {
        return getForecastBundleByWaypointId(waypointId)?.aggregatedForecast
    }

    override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? {
        return fetchAndSaveForecast(waypointId)
    }

    override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> {
        val waypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
        return waypointIds.mapNotNull { getForecastBundleByWaypointId(it) }
    }

    override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> {
        return getForecastBundlesByRouteId(routeId)
    }

    private suspend fun fetchAndSaveForecast(waypointId: String): WaypointForecastBundle {
        val waypoint = waypointDao.getWaypointById(waypointId)
            ?: return createFallbackBundle(waypointId, "Точка маршрута не найдена")

        val routeTypeStr = routeDao.getRouteTypeById(waypoint.routeId)
        val isWaterRoute = routeTypeStr == RouteType.WATER.name
        val now = System.currentTimeMillis()

        try {
            val response = openMeteoApi.getForecast(
                latitude = waypoint.latitude,
                longitude = waypoint.longitude
            )
            val hourly = response.hourly

            if (hourly != null && !hourly.time.isNullOrEmpty()) {
                val index = 0 // Take first available hour for simplicity
                val temperature = hourly.temperature2m?.getOrNull(index) ?: 0.0
                val windSpeed = hourly.windSpeed10m?.getOrNull(index) ?: 0.0
                val windDirection = hourly.windDirection10m?.getOrNull(index) ?: 0
                val precipProb = hourly.precipitationProbability?.getOrNull(index) ?: 0
                val pressure = hourly.surfacePressure?.getOrNull(index) ?: 1013.0

                val status = WeatherConditionEvaluator.evaluate(
                    windSpeedMs = windSpeed,
                    precipitationProbabilityPct = precipProb,
                    precipitationIntensityMmH = null,
                    waveHeightM = null,
                    wavePeriodSeconds = null,
                    isWaterRoute = isWaterRoute
                )

                val forecast = WeatherForecast(
                    id = "wf-$waypointId-${UUID.randomUUID()}",
                    waypointId = waypointId,
                    forecastTime = now + 10_800_000L,
                    temperatureC = temperature,
                    windSpeedMs = windSpeed,
                    windDirectionDeg = windDirection,
                    precipitationProbabilityPct = precipProb,
                    precipitationIntensityMmH = null,
                    pressureHpa = pressure,
                    waveHeightM = null,
                    wavePeriodSeconds = null,
                    sourceType = "AGGREGATED",
                    sourceName = "Open-Meteo",
                    lastUpdated = now,
                    conditionStatus = status
                )

                weatherForecastDao.deleteByWaypointId(waypointId)
                weatherForecastDao.upsertAll(listOf(forecast.toEntity()))

                return WaypointForecastBundle(
                    waypointId = waypointId,
                    sourceForecasts = emptyList(),
                    aggregatedForecast = forecast,
                    isStale = false,
                    message = null
                )
            }
        } catch (e: Exception) {
            // Network or parsing failed, fallback to DB
            return createFallbackBundle(waypointId, "Ошибка сети: показан последний сохраненный прогноз")
        }

        return createFallbackBundle(waypointId, "Нет данных от API: показан последний сохраненный прогноз")
    }

    private suspend fun createFallbackBundle(waypointId: String, message: String): WaypointForecastBundle {
        val stored = weatherForecastDao.getByWaypointId(waypointId).map { it.toDomain() }
        val aggregated = stored.firstOrNull { it.sourceType == "AGGREGATED" }
        val sources = stored.filter { it.sourceType != "AGGREGATED" }

        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = sources,
            aggregatedForecast = aggregated,
            isStale = true,
            message = message
        )
    }
}
