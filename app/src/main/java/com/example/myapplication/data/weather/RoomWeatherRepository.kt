package com.example.myapplication.data.weather

import com.example.myapplication.data.local.db.dao.RouteDao
import com.example.myapplication.data.local.db.dao.WaypointDao
import com.example.myapplication.data.local.db.dao.WeatherForecastDao
import com.example.myapplication.data.local.db.mapper.toDomain
import com.example.myapplication.data.local.db.mapper.toEntity
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.mock.MockForecastScenario
import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.domain.weather.MockForecastTimeResolver
import com.example.myapplication.domain.weather.WeatherConditionEvaluator
import com.example.myapplication.domain.weather.WeatherStatusExplainer
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

class RoomWeatherRepository(
    private val routeDao: RouteDao,
    private val waypointDao: WaypointDao,
    private val weatherForecastDao: WeatherForecastDao,
    private val settingsRepository: SettingsRepository
) : WeatherRepository {

    private data class PartialDataSpec(
        val missingFields: Set<String> = emptySet()
    ) {
        val isPartialData: Boolean = missingFields.isNotEmpty()

        fun explainForSource(sourceName: String?): String? {
            if (!isPartialData) return null
            val prefix = sourceName?.let { "Источник $it" } ?: "Источник прогноза"
            return "$prefix не вернул: ${missingFields.toSortedSet().joinToString()}."
        }

        fun explainForAggregated(): String? {
            if (!isPartialData) return null
            return "Часть источников не вернула: ${missingFields.toSortedSet().joinToString()}."
        }
    }

    private val refreshIterationByWaypointId = mutableMapOf<String, Int>()

    override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? {
        delay(250)
        return getForecastBundleByWaypointId(waypointId)?.aggregatedForecast
    }

    override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? {
        delay(380)
        val waypoint = waypointDao.getWaypointById(waypointId)
            ?: throw IllegalStateException("Точка маршрута не найдена")
        val timing = MockForecastTimeResolver.resolve(
            now = System.currentTimeMillis(),
            estimatedArrivalTime = waypoint.estimatedArrivalTime
        )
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
            return toBundle(
                waypointId = waypointId,
                items = stored,
                message = timing.message
            )
        }

        val iteration = refreshIterationByWaypointId[waypointId] ?: 0
        val generated = createBundleForWaypoint(
            waypointId = waypointId,
            refreshIteration = iteration,
            scenario = scenario,
            isWaterRoute = isWaterRoute(waypoint.routeId),
            estimatedArrivalTime = waypoint.estimatedArrivalTime
        )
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
        val isWaterRoute = isWaterRoute(routeId)

        val refreshed = mutableListOf<WaypointForecastBundle>()
        waypointIds.forEach { waypointId ->
            val waypoint = waypointDao.getWaypointById(waypointId)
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
                    if (waypoint == null) {
                        refreshed += WaypointForecastBundle(
                            waypointId = waypointId,
                            sourceForecasts = emptyList(),
                            aggregatedForecast = null,
                            isStale = true,
                            message = "Точка маршрута не найдена"
                        )
                        return@forEach
                    }
                    val iteration = nextIteration(waypointId)
                    val bundle = createBundleForWaypoint(
                        waypointId = waypointId,
                        refreshIteration = iteration,
                        scenario = scenario,
                        isWaterRoute = isWaterRoute,
                        estimatedArrivalTime = waypoint.estimatedArrivalTime
                    )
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
        scenario: MockForecastScenario,
        isWaterRoute: Boolean,
        estimatedArrivalTime: Long?
    ): WaypointForecastBundle {
        val now = System.currentTimeMillis()
        val timing = MockForecastTimeResolver.resolve(
            now = now,
            estimatedArrivalTime = estimatedArrivalTime
        )
        val forecastTime = timing.forecastTime
        val template = MockScenarioCatalog.templateForScenario(scenario)
        val waterTemplate = if (isWaterRoute) MockScenarioCatalog.waterTemplateForScenario(scenario) else null

        val sourceForecasts = MockScenarioCatalog.weatherSourceNames.mapIndexed { index, sourceName ->
            val partialDataSpec = resolveSourcePartialDataSpec(
                scenario = scenario,
                isWaterRoute = isWaterRoute,
                sourceIndex = index
            )
            val sourceSeed = waypointId.hashCode() + index * 37 + refreshIteration * 101
            val random = Random(sourceSeed)
            val sourceTemperature = template.temperatureC + random.nextDouble(-1.1, 1.1)
            val sourceWind = (template.windSpeedMs + random.nextDouble(-1.3, 1.3)).coerceAtLeast(0.1)
            val sourceDirection = ((template.windDirectionDeg + random.nextInt(-25, 26)) + 360) % 360
            val sourcePrecipProb = (template.precipitationProbabilityPct + random.nextInt(-8, 9))
                .coerceIn(0, 100)
            val sourcePrecipIntensity = if ("интенсивность осадков" in partialDataSpec.missingFields) {
                null
            } else {
                template.precipitationIntensityMmH?.let { base ->
                    (base + random.nextDouble(-2.2, 2.2)).coerceAtLeast(0.0)
                }
            }
            val sourcePressure = template.pressureHpa + random.nextDouble(-2.2, 2.2)
            val sourceWaveHeight = if ("высота волн" in partialDataSpec.missingFields) {
                null
            } else {
                waterTemplate?.let { water ->
                    (water.waveHeightM + random.nextDouble(-0.25, 0.25)).coerceAtLeast(0.0)
                }
            }
            val sourceWavePeriod = if ("период волнения" in partialDataSpec.missingFields) {
                null
            } else {
                waterTemplate?.let { water ->
                    (water.wavePeriodSeconds + random.nextDouble(-0.6, 0.6)).coerceAtLeast(0.1)
                }
            }

            val status = WeatherConditionEvaluator.evaluate(
                windSpeedMs = sourceWind,
                precipitationProbabilityPct = sourcePrecipProb,
                precipitationIntensityMmH = sourcePrecipIntensity,
                waveHeightM = sourceWaveHeight,
                wavePeriodSeconds = sourceWavePeriod,
                isWaterRoute = isWaterRoute
            )

            WeatherStatusExplainer.attach(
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
                waveHeightM = sourceWaveHeight,
                wavePeriodSeconds = sourceWavePeriod,
                sourceType = "SOURCE",
                sourceName = sourceName,
                lastUpdated = now,
                conditionStatus = status,
                isPartialData = partialDataSpec.isPartialData,
                partialDataExplanation = partialDataSpec.explainForSource(sourceName)
                )
            )
        }

        val aggregated = createAggregatedForecast(
            waypointId = waypointId,
            sourceForecasts = sourceForecasts,
            forecastTime = forecastTime,
            lastUpdated = now,
            refreshIteration = refreshIteration,
            isWaterRoute = isWaterRoute
        )

        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = sourceForecasts,
            aggregatedForecast = aggregated,
            message = timing.message
        )
    }

    private fun createAggregatedForecast(
        waypointId: String,
        sourceForecasts: List<WeatherForecast>,
        forecastTime: Long,
        lastUpdated: Long,
        refreshIteration: Int,
        isWaterRoute: Boolean
    ): WeatherForecast {
        val temperature = sourceForecasts.map { it.temperatureC }.average()
        val windSpeed = sourceForecasts.maxOf { it.windSpeedMs }
        val direction = sourceForecasts.map { it.windDirectionDeg }.average().roundToInt() % 360
        val precipProbability = sourceForecasts.maxOf { it.precipitationProbabilityPct }
        val precipIntensity = sourceForecasts.mapNotNull { it.precipitationIntensityMmH }.maxOrNull()
        val pressure = sourceForecasts.map { it.pressureHpa }.average()
        val waveHeight = if (isWaterRoute) {
            sourceForecasts.mapNotNull { it.waveHeightM }.maxOrNull()
        } else {
            null
        }
        val wavePeriod = if (isWaterRoute) {
            sourceForecasts.mapNotNull { it.wavePeriodSeconds }.averageOrNull()
        } else {
            null
        }

        val status = sourceForecasts
            .map { it.conditionStatus }
            .reduce { current, next -> WeatherConditionEvaluator.maxSeverity(current, next) }
        val aggregatedMissingFields = sourceForecasts
            .flatMap { forecast ->
                extractMissingFieldsFromForecast(forecast)
            }
            .toSet()

        return WeatherStatusExplainer.attach(
            WeatherForecast(
            id = "wf-$waypointId-aggregated-$refreshIteration",
            waypointId = waypointId,
            forecastTime = forecastTime,
            temperatureC = temperature,
            windSpeedMs = windSpeed,
            windDirectionDeg = direction,
            precipitationProbabilityPct = precipProbability,
            precipitationIntensityMmH = precipIntensity,
            pressureHpa = pressure,
            waveHeightM = waveHeight,
            wavePeriodSeconds = wavePeriod,
            sourceType = "AGGREGATED",
            sourceName = "Mock Aggregator",
            lastUpdated = lastUpdated,
            conditionStatus = status,
            isPartialData = aggregatedMissingFields.isNotEmpty(),
            partialDataExplanation = PartialDataSpec(aggregatedMissingFields).explainForAggregated()
            )
        )
    }

    private fun resolveSourcePartialDataSpec(
        scenario: MockForecastScenario,
        isWaterRoute: Boolean,
        sourceIndex: Int
    ): PartialDataSpec {
        if (scenario != MockForecastScenario.MISSING_PARAMS) {
            return PartialDataSpec()
        }

        val missingFields = buildSet {
            add("интенсивность осадков")
            if (isWaterRoute && sourceIndex % 2 == 0) {
                add("период волнения")
            }
            if (isWaterRoute && sourceIndex == MockScenarioCatalog.weatherSourceNames.lastIndex) {
                add("высота волн")
            }
        }
        return PartialDataSpec(missingFields)
    }

    private fun extractMissingFieldsFromForecast(forecast: WeatherForecast): Set<String> {
        val explanation = forecast.partialDataExplanation ?: return emptySet()
        val parts = explanation.substringAfter(": ", missingDelimiterValue = "")
        if (parts.isBlank()) return emptySet()
        return parts
            .removeSuffix(".")
            .split(", ")
            .filter { item -> item.isNotBlank() }
            .toSet()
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

    private suspend fun isWaterRoute(routeId: String): Boolean {
        return routeDao.getRouteTypeById(routeId) == RouteType.WATER.name
    }

    private fun List<Double>.averageOrNull(): Double? {
        return if (isEmpty()) null else average()
    }
}
