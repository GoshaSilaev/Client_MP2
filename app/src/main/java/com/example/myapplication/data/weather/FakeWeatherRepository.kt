package com.example.myapplication.data.weather

import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.data.mock.MockForecastScenario
import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.waypoints.WaypointsRepository
import com.example.myapplication.domain.weather.WeatherConditionEvaluator
import com.example.myapplication.domain.weather.WeatherStatusExplainer
import com.example.myapplication.model.WaypointForecastBundle
import com.example.myapplication.model.WeatherForecast
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

class FakeWeatherRepository(
    private val waypointsRepository: WaypointsRepository,
    private val settingsRepository: SettingsRepository
) : WeatherRepository {

    private data class CachedBundle(
        val sourceForecasts: List<WeatherForecast>,
        val aggregatedForecast: WeatherForecast?
    )

    private val bundleCacheByWaypointId = mutableMapOf<String, CachedBundle>()
    private val refreshIterationByWaypointId = mutableMapOf<String, Int>()

    override suspend fun getForecastByWaypointId(waypointId: String): WeatherForecast? {
        delay(450)
        return getForecastBundleByWaypointId(waypointId)?.aggregatedForecast
    }

    override suspend fun getForecastBundleByWaypointId(waypointId: String): WaypointForecastBundle? {
        delay(550)
        val mockMode = currentMockMode()
        val scenario = resolveScenario(waypointId, mockMode)
        when (scenario) {
            MockForecastScenario.ERROR ->
                throw IllegalStateException("Mock ошибка загрузки прогноза")

            MockForecastScenario.EMPTY -> return WaypointForecastBundle(
                waypointId = waypointId,
                sourceForecasts = emptyList(),
                aggregatedForecast = null
            )

            else -> Unit
        }

        val cached = bundleCacheByWaypointId[waypointId]
        if (cached != null && mockMode == MockForecastMode.AUTO) {
            val refreshedAt = System.currentTimeMillis()
            val updatedSources = cached.sourceForecasts.map { it.copy(lastUpdated = refreshedAt) }
            val updatedAggregated = cached.aggregatedForecast?.copy(lastUpdated = refreshedAt)
            val refreshedBundle = CachedBundle(updatedSources, updatedAggregated)
            bundleCacheByWaypointId[waypointId] = refreshedBundle
            return WaypointForecastBundle(
                waypointId = waypointId,
                sourceForecasts = refreshedBundle.sourceForecasts,
                aggregatedForecast = refreshedBundle.aggregatedForecast
            )
        }

        val created = createBundleForWaypoint(waypointId, scenario)
        bundleCacheByWaypointId[waypointId] = created
        return WaypointForecastBundle(
            waypointId = waypointId,
            sourceForecasts = created.sourceForecasts,
            aggregatedForecast = created.aggregatedForecast
        )
    }

    override suspend fun getForecastBundlesByRouteId(routeId: String): List<WaypointForecastBundle> {
        delay(700)
        return buildRouteBundles(routeId, refresh = false)
    }

    override suspend fun refreshForecastByRouteId(routeId: String): List<WaypointForecastBundle> {
        delay(950)
        return buildRouteBundles(routeId, refresh = true)
    }

    private suspend fun buildRouteBundles(
        routeId: String,
        refresh: Boolean
    ): List<WaypointForecastBundle> {
        val waypoints = waypointsRepository.getWaypoints(routeId)
        if (waypoints.isEmpty()) return emptyList()
        val mockMode = currentMockMode()

        return waypoints.mapNotNull { waypoint ->
            if (refresh) {
                refreshIterationByWaypointId[waypoint.id] = nextIteration(waypoint.id)
                val scenario = resolveScenario(waypoint.id, mockMode)
                when (scenario) {
                    MockForecastScenario.ERROR -> throw IllegalStateException("Mock ошибка обновления прогноза")
                    MockForecastScenario.EMPTY -> {
                        bundleCacheByWaypointId.remove(waypoint.id)
                        WaypointForecastBundle(
                            waypointId = waypoint.id,
                            sourceForecasts = emptyList(),
                            aggregatedForecast = null
                        )
                    }

                    else -> {
                        val refreshed = createBundleForWaypoint(waypoint.id, scenario)
                        bundleCacheByWaypointId[waypoint.id] = refreshed
                        WaypointForecastBundle(
                            waypointId = waypoint.id,
                            sourceForecasts = refreshed.sourceForecasts,
                            aggregatedForecast = refreshed.aggregatedForecast
                        )
                    }
                }
            } else {
                getForecastBundleByWaypointId(waypoint.id)
            }
        }
    }

    private fun createBundleForWaypoint(
        waypointId: String,
        scenario: MockForecastScenario
    ): CachedBundle {
        val now = System.currentTimeMillis()
        val forecastTime = now + 10_800_000L
        val template = MockScenarioCatalog.templateForScenario(scenario)
        val refreshIteration = refreshIterationByWaypointId[waypointId] ?: 0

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
            val waterTemplate = if (isWaterWaypoint(waypointId)) {
                MockScenarioCatalog.waterTemplateForScenario(scenario)
            } else {
                null
            }
            val sourceWaveHeight = waterTemplate?.let { water ->
                (water.waveHeightM + random.nextDouble(-0.25, 0.25)).coerceAtLeast(0.0)
            }
            val sourceWavePeriod = waterTemplate?.let { water ->
                (water.wavePeriodSeconds + random.nextDouble(-0.6, 0.6)).coerceAtLeast(0.1)
            }

            val status = WeatherConditionEvaluator.evaluate(
                windSpeedMs = sourceWind,
                precipitationProbabilityPct = sourcePrecipProb,
                precipitationIntensityMmH = sourcePrecipIntensity,
                waveHeightM = sourceWaveHeight,
                wavePeriodSeconds = sourceWavePeriod,
                isWaterRoute = waterTemplate != null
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
                conditionStatus = status
                )
            )
        }

        val aggregated = createAggregatedForecast(
            waypointId = waypointId,
            sourceForecasts = sourceForecasts,
            forecastTime = forecastTime,
            lastUpdated = now,
            refreshIteration = refreshIteration
        )

        return CachedBundle(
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
        val waveHeight = sourceForecasts.mapNotNull { it.waveHeightM }.maxOrNull()
        val wavePeriod = sourceForecasts.mapNotNull { it.wavePeriodSeconds }.averageOrNull()

        val status = sourceForecasts
            .map { it.conditionStatus }
            .reduce { current, next ->
                WeatherConditionEvaluator.maxSeverity(current, next)
            }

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
            conditionStatus = status
            )
        )
    }

    private fun nextIteration(waypointId: String): Int {
        val current = refreshIterationByWaypointId[waypointId] ?: 0
        return current + 1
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

    private fun isWaterWaypoint(waypointId: String): Boolean {
        return waypointId.contains("route-2", ignoreCase = true) ||
            waypointId.contains("water", ignoreCase = true)
    }

    private fun List<Double>.averageOrNull(): Double? {
        return if (isEmpty()) null else average()
    }
}
