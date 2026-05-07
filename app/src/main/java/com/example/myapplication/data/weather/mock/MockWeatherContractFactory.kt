package com.example.myapplication.data.weather.mock

import com.example.myapplication.data.mock.MockForecastScenario
import com.example.myapplication.data.mock.MockScenarioCatalog
import com.example.myapplication.data.weather.contract.ForecastPayload
import com.example.myapplication.data.weather.contract.WaypointForecastRequest
import com.example.myapplication.data.weather.contract.WaypointForecastResponse
import com.example.myapplication.data.weather.contract.toDomain
import com.example.myapplication.domain.weather.WeatherConditionEvaluator
import com.example.myapplication.domain.weather.WeatherStatusExplainer
import com.example.myapplication.model.RouteType
import kotlin.math.roundToInt
import kotlin.random.Random

class MockWeatherContractFactory {

    fun createWaypointForecastResponse(
        request: WaypointForecastRequest,
        scenario: MockForecastScenario,
        refreshIteration: Int,
        message: String? = null
    ): WaypointForecastResponse {
        val isWaterRoute = request.routeType == RouteType.WATER
        val template = MockScenarioCatalog.templateForScenario(scenario)
        val waterTemplate = if (isWaterRoute) {
            MockScenarioCatalog.waterTemplateForScenario(scenario)
        } else {
            null
        }
        val windowStart = request.estimatedArrivalTime
        val windowEnd = request.estimatedDepartureTime?.takeIf { departure ->
            windowStart != null && departure > windowStart
        }

        val sourceForecasts = MockScenarioCatalog.weatherSourceNames.mapIndexed { index, sourceName ->
            val partialDataSpec = resolveSourcePartialDataSpec(
                scenario = scenario,
                isWaterRoute = isWaterRoute,
                sourceIndex = index
            )
            val sourceSeed = request.waypointId.hashCode() + index * 37 + refreshIteration * 101
            val random = Random(sourceSeed)

            val temperature = template.temperatureC + random.nextDouble(-1.1, 1.1)
            val windSpeed = (template.windSpeedMs + random.nextDouble(-1.3, 1.3)).coerceAtLeast(0.1)
            val windDirection = ((template.windDirectionDeg + random.nextInt(-25, 26)) + 360) % 360
            val precipitationProbability = (template.precipitationProbabilityPct + random.nextInt(-8, 9))
                .coerceIn(0, 100)
            val precipitationIntensity = if ("интенсивность осадков" in partialDataSpec.missingFields) {
                null
            } else {
                template.precipitationIntensityMmH?.let { base ->
                    (base + random.nextDouble(-2.2, 2.2)).coerceAtLeast(0.0)
                }
            }
            val pressure = template.pressureHpa + random.nextDouble(-2.2, 2.2)
            val waveHeight = if ("высота волн" in partialDataSpec.missingFields) {
                null
            } else {
                waterTemplate?.let { water ->
                    (water.waveHeightM + random.nextDouble(-0.25, 0.25)).coerceAtLeast(0.0)
                }
            }
            val wavePeriod = if ("период волнения" in partialDataSpec.missingFields) {
                null
            } else {
                waterTemplate?.let { water ->
                    (water.wavePeriodSeconds + random.nextDouble(-0.6, 0.6)).coerceAtLeast(0.1)
                }
            }

            val status = WeatherConditionEvaluator.evaluate(
                windSpeedMs = windSpeed,
                precipitationProbabilityPct = precipitationProbability,
                precipitationIntensityMmH = precipitationIntensity,
                waveHeightM = waveHeight,
                wavePeriodSeconds = wavePeriod,
                isWaterRoute = isWaterRoute
            )

            attachStatusExplanation(
                ForecastPayload(
                    id = "wf-${request.waypointId}-$index-$refreshIteration",
                    waypointId = request.waypointId,
                    forecastTime = request.forecastTime,
                    forecastWindowStart = windowStart.takeIf { windowEnd != null },
                    forecastWindowEnd = windowEnd,
                    worstForecastTime = request.forecastTime.takeIf { windowEnd != null },
                    temperatureC = temperature,
                    temperatureMinC = if (windowEnd != null) temperature - random.nextDouble(0.5, 2.0) else null,
                    temperatureMaxC = if (windowEnd != null) temperature + random.nextDouble(0.5, 2.0) else null,
                    windSpeedMs = windSpeed,
                    windSpeedMinMs = if (windowEnd != null) (windSpeed - random.nextDouble(0.5, 2.0)).coerceAtLeast(0.0) else null,
                    windSpeedMaxMs = if (windowEnd != null) windSpeed + random.nextDouble(0.5, 2.0) else null,
                    windDirectionDeg = windDirection,
                    precipitationProbabilityPct = precipitationProbability,
                    precipitationProbabilityMaxPct = if (windowEnd != null) {
                        (precipitationProbability + random.nextInt(0, 16)).coerceAtMost(100)
                    } else {
                        null
                    },
                    precipitationIntensityMmH = precipitationIntensity,
                    precipitationIntensityMaxMmH = if (windowEnd != null) {
                        precipitationIntensity?.plus(random.nextDouble(0.0, 2.0))
                    } else {
                        null
                    },
                    pressureHpa = pressure,
                    waveHeightM = waveHeight,
                    wavePeriodSeconds = wavePeriod,
                    sourceType = "SOURCE",
                    sourceName = sourceName,
                    lastUpdated = request.requestedAt,
                    conditionStatus = status,
                    isPartialData = partialDataSpec.isPartialData,
                    partialDataExplanation = partialDataSpec.explainForSource(sourceName),
                    missingFields = partialDataSpec.missingFields
                )
            )
        }

        val aggregatedForecast = createAggregatedForecast(
            request = request,
            sourceForecasts = sourceForecasts,
            refreshIteration = refreshIteration
        )

        return WaypointForecastResponse(
            waypointId = request.waypointId,
            sourceForecasts = sourceForecasts,
            aggregatedForecast = aggregatedForecast,
            message = message
        )
    }

    private fun createAggregatedForecast(
        request: WaypointForecastRequest,
        sourceForecasts: List<ForecastPayload>,
        refreshIteration: Int
    ): ForecastPayload {
        val isWaterRoute = request.routeType == RouteType.WATER
        val hasWindow = request.estimatedArrivalTime != null &&
            request.estimatedDepartureTime != null &&
            request.estimatedDepartureTime > request.estimatedArrivalTime
        val missingFields = sourceForecasts
            .flatMap { payload -> payload.missingFields }
            .toSet()

        val status = sourceForecasts
            .map { payload -> payload.conditionStatus }
            .reduce { current, next -> WeatherConditionEvaluator.maxSeverity(current, next) }

        return attachStatusExplanation(
            ForecastPayload(
                id = "wf-${request.waypointId}-aggregated-$refreshIteration",
                waypointId = request.waypointId,
                forecastTime = request.forecastTime,
                forecastWindowStart = request.estimatedArrivalTime.takeIf { hasWindow },
                forecastWindowEnd = request.estimatedDepartureTime.takeIf { hasWindow },
                worstForecastTime = request.forecastTime.takeIf { hasWindow },
                temperatureC = sourceForecasts.map { payload -> payload.temperatureC }.average(),
                temperatureMinC = if (hasWindow) {
                    sourceForecasts.mapNotNull { payload -> payload.temperatureMinC ?: payload.temperatureC }.minOrNull()
                } else {
                    null
                },
                temperatureMaxC = if (hasWindow) {
                    sourceForecasts.mapNotNull { payload -> payload.temperatureMaxC ?: payload.temperatureC }.maxOrNull()
                } else {
                    null
                },
                windSpeedMs = sourceForecasts.maxOf { payload -> payload.windSpeedMs },
                windSpeedMinMs = if (hasWindow) {
                    sourceForecasts.mapNotNull { payload -> payload.windSpeedMinMs ?: payload.windSpeedMs }.minOrNull()
                } else {
                    null
                },
                windSpeedMaxMs = if (hasWindow) {
                    sourceForecasts.mapNotNull { payload -> payload.windSpeedMaxMs ?: payload.windSpeedMs }.maxOrNull()
                } else {
                    null
                },
                windDirectionDeg = sourceForecasts
                    .map { payload -> payload.windDirectionDeg }
                    .average()
                    .roundToInt() % 360,
                precipitationProbabilityPct = sourceForecasts.maxOf { payload ->
                    payload.precipitationProbabilityPct
                },
                precipitationProbabilityMaxPct = if (hasWindow) {
                    sourceForecasts.maxOfOrNull { payload ->
                        payload.precipitationProbabilityMaxPct ?: payload.precipitationProbabilityPct
                    }
                } else {
                    null
                },
                precipitationIntensityMmH = sourceForecasts
                    .mapNotNull { payload -> payload.precipitationIntensityMmH }
                    .maxOrNull(),
                precipitationIntensityMaxMmH = if (hasWindow) {
                    sourceForecasts
                        .mapNotNull { payload -> payload.precipitationIntensityMaxMmH ?: payload.precipitationIntensityMmH }
                        .maxOrNull()
                } else {
                    null
                },
                pressureHpa = sourceForecasts.map { payload -> payload.pressureHpa }.average(),
                waveHeightM = if (isWaterRoute) {
                    sourceForecasts.mapNotNull { payload -> payload.waveHeightM }.maxOrNull()
                } else {
                    null
                },
                wavePeriodSeconds = if (isWaterRoute) {
                    sourceForecasts
                        .mapNotNull { payload -> payload.wavePeriodSeconds }
                        .averageOrNull()
                } else {
                    null
                },
                sourceType = "AGGREGATED",
                sourceName = "Демо-агрегатор",
                lastUpdated = request.requestedAt,
                conditionStatus = status,
                isPartialData = missingFields.isNotEmpty(),
                partialDataExplanation = PartialDataSpec(missingFields).explainForAggregated(),
                missingFields = missingFields
            )
        )
    }

    private fun attachStatusExplanation(payload: ForecastPayload): ForecastPayload {
        val explained = WeatherStatusExplainer.attach(payload.toDomain())
        return payload.copy(statusExplanation = explained.statusExplanation)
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

    private fun List<Double>.averageOrNull(): Double? {
        return if (isEmpty()) null else average()
    }
}
