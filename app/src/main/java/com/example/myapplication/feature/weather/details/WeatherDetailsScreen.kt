package com.example.myapplication.feature.weather.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.model.hasForecastWindow
import com.example.myapplication.feature.weather.common.WeatherIssuesBlock
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.OsmRouteMap
import com.example.myapplication.ui.components.OsmRouteMarker
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.formatPressure
import com.example.myapplication.ui.format.formatPrecipitationIntensity
import com.example.myapplication.ui.format.formatPercent
import com.example.myapplication.ui.format.formatTemperatureRange
import com.example.myapplication.ui.format.formatTimestamp
import com.example.myapplication.ui.format.formatTimestampRangeOrDash
import com.example.myapplication.ui.format.formatWaveHeight
import com.example.myapplication.ui.format.formatWavePeriod
import com.example.myapplication.ui.format.formatWindSpeedRange
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherDetailsScreen(
    uiState: WeatherDetailsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Прогноз остановки") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            WeatherDetailsUiState.Loading -> {
                AppEmptyState(
                    title = "Прогноз загружается",
                    message = "Открываем прогноз для выбранной остановки.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WeatherDetailsUiState.Empty -> {
                AppEmptyState(
                    title = "Прогноз пока пуст",
                    message = "Для остановки \"${uiState.waypointName}\" еще нет прогноза.",
                    actionText = "Обновить",
                    onAction = onRefresh,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WeatherDetailsUiState.Error -> {
                RetryState(
                    title = "Не удалось открыть прогноз",
                    message = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WeatherDetailsUiState.Content -> {
                val aggregated = uiState.aggregatedForecast
                val mapMarkers = remember(
                    uiState.latitude,
                    uiState.longitude,
                    uiState.waypointName,
                    aggregated?.conditionStatus
                ) {
                    listOf(
                        OsmRouteMarker(
                            id = WEATHER_DETAILS_MARKER_ID,
                            latitude = uiState.latitude,
                            longitude = uiState.longitude,
                            title = uiState.waypointName,
                            status = aggregated?.conditionStatus
                        )
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                    ,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = uiState.waypointName,
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    item {
                        AppSectionCard(
                            title = "Место остановки"
                        ) {
                            OsmRouteMap(
                                route = null,
                                markers = mapMarkers,
                                focusedMarkerId = WEATHER_DETAILS_MARKER_ID,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onRefresh,
                                enabled = !uiState.isRefreshing,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (uiState.isRefreshing) "Обновление..." else "Обновить")
                            }
                            TextButton(
                                onClick = onRetry,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Перечитать")
                            }
                        }
                    }

                    if (!uiState.message.isNullOrBlank()) {
                        item {
                            AppMessageCard(
                                message = uiState.message,
                                tone = if (uiState.isStale) MessageTone.Warning else MessageTone.Info
                            )
                        }
                    }
                    if (!uiState.refreshMessage.isNullOrBlank()) {
                        item {
                            AppMessageCard(
                                message = uiState.refreshMessage,
                                tone = if (uiState.refreshMessage.contains("не удалось", ignoreCase = true)) {
                                    MessageTone.Error
                                } else {
                                    MessageTone.Info
                                }
                            )
                        }
                    }
                    if (uiState.hasPartialData) {
                        item {
                            AppMessageCard(
                                message = uiState.partialDataMessage
                                    ?: "Часть погодных данных недоступна. Показываем то, что удалось получить.",
                                tone = MessageTone.Warning
                            )
                        }
                    }

                    if (aggregated != null) {
                        item {
                            AppSectionCard(
                                title = "Прогноз",
                                subtitle = "Обновлено ${formatTimestamp(aggregated.lastUpdated)}"
                            ) {
                                WeatherStatusBadge(
                                    status = aggregated.conditionStatus,
                                    includePrefix = true
                                )
                                ForecastDetailsCard(
                                    forecast = aggregated,
                                    routeType = uiState.routeType,
                                    useImperialUnits = uiState.useImperialUnits
                                )
                            }
                        }
                    } else {
                        item {
                            AppMessageCard(
                                message = "Прогноз пока недоступен. Попробуй обновить позже.",
                                tone = MessageTone.Warning
                            )
                        }
                    }

                    if (uiState.sourceForecasts.isNotEmpty()) {
                        item {
                            Text(
                                text = "Источники",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(
                            items = uiState.sourceForecasts,
                            key = { forecast -> forecast.id }
                        ) { forecast ->
                            AppSectionCard(
                                title = forecast.sourceName ?: "Источник",
                                subtitle = "Обновлено ${formatTimestamp(forecast.lastUpdated)}"
                            ) {
                                WeatherStatusBadge(
                                    status = forecast.conditionStatus,
                                    includePrefix = true
                                )
                                ForecastDetailsCard(
                                    forecast = forecast,
                                    routeType = uiState.routeType,
                                    useImperialUnits = uiState.useImperialUnits
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val WEATHER_DETAILS_MARKER_ID = "weather-details-stop"

@Composable
private fun ForecastDetailsCard(
    forecast: WeatherForecast,
    routeType: RouteType?,
    useImperialUnits: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val hasForecastWindow = forecast.hasForecastWindow()
        WeatherField(
            "Температура",
            formatTemperatureRange(
                forecast.temperatureMinC.takeIf { hasForecastWindow },
                forecast.temperatureMaxC.takeIf { hasForecastWindow },
                forecast.temperatureC,
                useImperialUnits
            )
        )
        WeatherField(
            "Ветер",
            formatWindSpeedRange(
                forecast.windSpeedMinMs.takeIf { hasForecastWindow },
                forecast.windSpeedMaxMs.takeIf { hasForecastWindow },
                forecast.windSpeedMs,
                useImperialUnits
            )
        )
        WeatherField("Направление ветра", formatWindDirection(forecast.windDirectionDeg))
        WeatherField(
            "Вероятность осадков",
            formatPercent(
                forecast.precipitationProbabilityMaxPct
                    .takeIf { hasForecastWindow }
                    ?: forecast.precipitationProbabilityPct
            )
        )
        WeatherField(
            "Интенсивность осадков",
            formatPrecipitationIntensity(
                forecast.precipitationIntensityMaxMmH
                    .takeIf { hasForecastWindow }
                    ?: forecast.precipitationIntensityMmH,
                useImperialUnits
            )
        )
        WeatherField("Давление", formatPressure(forecast.pressureHpa))
        if (routeType == RouteType.WATER) {
            WeatherField("Высота волн", formatWaveHeight(forecast.waveHeightM, useImperialUnits))
            WeatherField("Период волнения", formatWavePeriod(forecast.wavePeriodSeconds))
        }
        WeatherField(
            "Период прогноза",
            formatTimestampRangeOrDash(
                forecast.forecastWindowStart.takeIf { hasForecastWindow } ?: forecast.forecastTime,
                forecast.forecastWindowEnd.takeIf { hasForecastWindow }
            )
        )
        WeatherIssuesBlock(
            forecast = forecast,
            useImperialUnits = useImperialUnits
        )
        WeatherField("Последнее обновление", formatTimestamp(forecast.lastUpdated))
    }
}

@Composable
private fun WeatherField(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun formatWindDirection(degrees: Int?): String {
    if (degrees == null) return "Нет данных"
    return "$degrees° (${directionLabel(degrees)})"
}

private fun directionLabel(degrees: Int): String {
    val normalized = ((degrees % 360) + 360) % 360
    return when (normalized) {
        in 0..22, in 338..359 -> "С"
        in 23..67 -> "СВ"
        in 68..112 -> "В"
        in 113..157 -> "ЮВ"
        in 158..202 -> "Ю"
        in 203..247 -> "ЮЗ"
        in 248..292 -> "З"
        else -> "СЗ"
    }
}

@Preview(showBackground = true)
@Composable
private fun WeatherDetailsPreview() {
    MyApplicationTheme {
        WeatherDetailsScreen(
            uiState = WeatherDetailsUiState.Content(
                waypointName = "Смотровая точка",
                latitude = 61.7921,
                longitude = 34.4022,
                routeType = RouteType.WATER,
                aggregatedForecast = WeatherForecast(
                    id = "wf-1",
                    waypointId = "wp-1",
                    forecastTime = System.currentTimeMillis() + 3_600_000,
                    temperatureC = 12.6,
                    windSpeedMs = 13.8,
                    windDirectionDeg = 122,
                    precipitationProbabilityPct = 74,
                    precipitationIntensityMmH = 1.2,
                    pressureHpa = 1011.3,
                    waveHeightM = 1.5,
                    wavePeriodSeconds = 4.9,
                    sourceType = "AGGREGATED",
                    sourceName = "Демо-агрегатор",
                    lastUpdated = System.currentTimeMillis(),
                    conditionStatus = WeatherConditionStatus.ATTENTION
                ),
                sourceForecasts = listOf(
                    WeatherForecast(
                        id = "wf-1-openmeteo",
                        waypointId = "wp-1",
                        forecastTime = System.currentTimeMillis() + 3_600_000,
                        temperatureC = 12.1,
                        windSpeedMs = 12.9,
                        windDirectionDeg = 118,
                        precipitationProbabilityPct = 73,
                        precipitationIntensityMmH = 1.0,
                        pressureHpa = 1011.1,
                        waveHeightM = 1.4,
                        wavePeriodSeconds = 4.6,
                        sourceType = "SOURCE",
                        sourceName = "Open-Meteo",
                        lastUpdated = System.currentTimeMillis(),
                        conditionStatus = WeatherConditionStatus.ATTENTION
                    )
                ),
                statusExplanation = "Итоговый статус: Внимание. Причины: ветер > 12 м/с",
                hasPartialData = false,
                isStale = true,
                message = "Показан последний сохраненный прогноз."
            ),
            onBack = {},
            onRetry = {},
            onRefresh = {}
        )
    }
}
