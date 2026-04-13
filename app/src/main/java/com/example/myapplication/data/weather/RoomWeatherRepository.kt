package com.example.myapplication.data.weather

import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.mock.MockForecastScenario
import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.domain.weather.WeatherConditionEvaluator
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

class RoomWeatherRepository(
    private val waypointDao: WaypointDao,
    private val weatherForecastDao: WeatherForecastDao,
    private val settingsRepository: SettingsRepository
) : WeatherRepository {

    private val refreshIterationByWaypointId = mutableMapOf<String, Int>()

    override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? {
        delay(250)
        return getForecastBundleByWaypointId(waypointId)?.aggregatedForecast
    }

    override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? {
        delay(380)
        val mockMode = currentMockMode()
        val stored = loadStoredForecasts(waypointId)
        val scenario = resolveScenario(waypointId, mockMode)
        when (scenario) {
            MockForecastScenario.ERROR -> {
                if (stored.isNotEmpty()) {
                    return toBundle(
                        waypointId = waypointId,
                        items = stored,
                        isStale = true,
                        message = "Показан последний сохраненный прогноз. Обновление сейчас недоступно."
                    )
                }
                throw IllegalStateException("Mock ошибка загрузки прогноза")
            }
            MockForecastScenario.EMPTY -> {
                weatherForecastDao.deleteByWaypointId(waypointId)
                return WaypointForecastBundle(
                    waypointId = waypointId,
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null
                )
            }

            else -> Unit
        }

        if (stored.isNotEmpty() && mockMode == MockForecastMode.AUTO) {
            return toBundle(waypointId, stored)
        }

        val iteration = refreshIterationByWaypointId[waypointId] ?: 0
        val generated = createBundleForWaypoint(waypointId, iteration, scenario)
        persistBundle(generated)
        return generated
    }

    override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> {
        delay(520)
        val waypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
        if (waypointIds.isEmpty()) return emptyList()
        return waypointIds.map { waypointId ->
            runCatching {
                getForecastBundleByWaypointId(waypointId)
            }.getOrElse { error ->
                WaypointForecastBundle(
                    waypointId = waypointId,
                    sourceForecasts = emptyList(),
                    aggregatedForecast = null,
                    isStale = true,
                    message = error.message ?: "Не удалось загрузить прогноз"
                )
            } ?: WaypointForecastBundle(
                waypointId = waypointId,
                sourceForecasts = emptyList(),
                aggregatedForecast = null
            )
        }
    }

    override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> {
        delay(760)
        val waypointIds = waypointDao.getWaypointIdsByRouteId(routeId)
        if (waypointIds.isEmpty()) return emptyList()
        val mockMode = currentMockMode()

        val refreshed = mutableListOf<WaypointForecastBundle>()
        waypointIds.forEach { waypointId ->
            val scenario = resolveScenario(waypointId, mockMode)
            when (scenario) {
                MockForecastScenario.ERROR -> {
                    refreshed += loadStoredBundleOrFallback(
                        waypointId = waypointId,
                        message = "Не удалось обновить прогноз. Показана последняя сохраненная версия."
                    )
                }
                MockForecastScenario.EMPTY -> {
                    weatherForecastDao.deleteByWaypointId(waypointId)
                    refreshed += WaypointForecastBundle(
                        waypointId = waypointId,
                        sourceForecasts = emptyList(),
                        aggregatedForecast = null
                    )
                }

                else -> {
                    val iteration = nextIteration(waypointId)
                    val bundle = createBundleForWaypoint(waypointId, iteration, scenario)
                    persistBundle(bundle)
                    refreshed += bundle
                }
            }
        }

        return refreshed
    }

    private suspend fun loadStoredBundleOrFallback(
        waypointId: String,
        message: String
    ): WaypointForecastBundle {
        val stored = loadStoredForecasts(waypointId)
        if (stored.isNotEmpty()) {
            return toBundle(
                waypointId = waypointId,
                items = stored,
                isStale = true,
                message = message
            )
        }
        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = emptyList(),
            aggregatedForecast = null,
            isStale = true,
            message = message
        )
    }

    private suspend fun loadStoredForecasts(waypointId: String): List<WeatherForecast> {
        return weatherForecastDao.getByWaypointId(waypointId).map { entity -> entity.toDomain() }
    }

    private suspend fun persistBundle(bundle: WaypointForecastBundle) {
        weatherForecastDao.deleteByWaypointId(bundle.waypointId)
        val entities = bundle.sourceForecasts.map { forecast -> forecast.toEntity() } +
            listOfNotNull(bundle.aggregatedForecast?.toEntity())
        if (entities.isNotEmpty()) {
            weatherForecastDao.upsertAll(entities)
        }
    }

    private fun toBundle(
        waypointId: String,
        items: List<WeatherForecast>,
        isStale: Boolean = false,
        message: String? = null
    ): WaypointForecastBundle {
        val aggregated = items.firstOrNull { forecast -> forecast.sourceType == "AGGREGATED" }
        val sources = items
            .filter { forecast -> forecast.sourceType != "AGGREGATED" }
            .sortedBy { forecast -> forecast.sourceName ?: forecast.id }
        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = sources,
            aggregatedForecast = aggregated,
            isStale = isStale,
            message = message
        )
    }

    private suspend fun createBundleForWaypoint(
        waypointId: String,
        refreshIteration: Int,
        scenario: MockForecastScenario
    ): WaypointForecastBundle {
        val now = System.currentTimeMillis()
        val forecastTime = now + 10_800_000L
        val template = MockScenarioCatalog.templateForScenario(scenario)

        val sourceForecasts = MockScenarioCatalog.weatherSourceNames.mapIndexed { index, sourceName ->
            val sourceSeed = waypointId.hashCode() + index * 37 + refreshIteration * 101
            val random = Random(sourceSeed)
            val sourceTemperature = template.temperatureC + random.nextDouble(-1.1, 1.1)
            val sourceWind = (template.windSpeedMs + random.nextDouble(-1.3, 1.3)).coerceAtLeast(0.1)
            val sourceDirection = ((template.windDirectionDeg + random.nextInt(-25, 26)) + 360) % 360
            val sourcePrecipProb = (template.precipitationProbabilityPct + random.nextInt(-8, 9))
                .coerceIn(0, 100)
            val sourcePrecipIntensity = template.precipitationIntensityMmH?.let { base ->
                (base + random.nextDouble(-2.2, 2.2)).coerceAtLeast(0.0)
            }
            val sourcePressure = template.pressureHpa + random.nextDouble(-2.2, 2.2)

            val status = WeatherConditionEvaluator.evaluate(
                windSpeedMs = sourceWind,
                precipitationProbabilityPct = sourcePrecipProb,
                precipitationIntensityMmH = sourcePrecipIntensity
            )

            WeatherForecast(
                id = "wf-$waypointId-$index-$refreshIteration",
                waypointId = waypointId,
                forecastTime = forecastTime,
                temperatureC = sourceTemperature,
                windSpeedMs = sourceWind,
                windDirectionDeg = sourceDirection,
                precipitationProbabilityPct = sourcePrecipProb,
                precipitationIntensityMmH = sourcePrecipIntensity,
                pressureHpa = sourcePressure,
                sourceType = "SOURCE",
                sourceName = sourceName,
                lastUpdated = now,
                conditionStatus = status
            )
        }

        val aggregated = createAggregatedForecast(
            waypointId = waypointId,
            sourceForecasts = sourceForecasts,
            forecastTime = forecastTime,
            lastUpdated = now,
            refreshIteration = refreshIteration
        )

        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = sourceForecasts,
            aggregatedForecast = aggregated
        )
    }

    private fun createAggregatedForecast(
        waypointId: String,
        sourceForecasts: List<WeatherForecast>,
        forecastTime: Long,
        lastUpdated: Long,
        refreshIteration: Int
    ): WeatherForecast {
        val temperature = sourceForecasts.map { it.temperatureC }.average()
        val windSpeed = sourceForecasts.maxOf { it.windSpeedMs }
        val direction = sourceForecasts.map { it.windDirectionDeg }.average().roundToInt() % 360
        val precipProbability = sourceForecasts.maxOf { it.precipitationProbabilityPct }
        val precipIntensity = sourceForecasts.mapNotNull { it.precipitationIntensityMmH }.maxOrNull()
        val pressure = sourceForecasts.map { it.pressureHpa }.average()

        val status = sourceForecasts
            .map { it.conditionStatus }
            .reduce { current, next -> WeatherConditionEvaluator.maxSeverity(current, next) }

        return WeatherForecast(
            id = "wf-$waypointId-aggregated-$refreshIteration",
            waypointId = waypointId,
            forecastTime = forecastTime,
            temperatureC = temperature,
            windSpeedMs = windSpeed,
            windDirectionDeg = direction,
            precipitationProbabilityPct = precipProbability,
            precipitationIntensityMmH = precipIntensity,
            pressureHpa = pressure,
            sourceType = "AGGREGATED",
            sourceName = "Mock Aggregator",
            lastUpdated = lastUpdated,
            conditionStatus = status
        )
    }

    private fun nextIteration(waypointId: String): Int {
        val next = (refreshIterationByWaypointId[waypointId] ?: 0) + 1
        refreshIterationByWaypointId[waypointId] = next
        return next
    }

    private suspend fun currentMockMode(): MockForecastMode {
        return settingsRepository.getSettings().mockForecastMode
    }

    private fun resolveScenario(
        waypointId: String,
        mode: MockForecastMode
    ): MockForecastScenario {
        return MockScenarioCatalog.resolveScenario(waypointId, mode)
    }
}
