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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.domain.weather.WeatherStatusExplainer
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.formatPressure
import com.example.myapplication.ui.format.formatPrecipitationIntensity
import com.example.myapplication.ui.format.formatTemperature
import com.example.myapplication.ui.format.formatTimestamp
import com.example.myapplication.ui.format.formatWaveHeight
import com.example.myapplication.ui.format.formatWavePeriod
import com.example.myapplication.ui.format.formatWindSpeed
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherDetailsScreen(
    uiState: WeatherDetailsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Прогноз по точке") },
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
                    message = "Подтягиваем агрегированный результат и forecast по отдельным источникам.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WeatherDetailsUiState.Empty -> {
                AppEmptyState(
                    title = "Прогноз пока пуст",
                    message = "Для точки \"${uiState.waypointName}\" еще нет сохраненных данных прогноза.",
                    actionText = "Обновить",
                    onAction = onRetry,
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

                    if (uiState.isMockData) {
                        item {
                            AppMessageCard(
                                message = "Источник данных: локальный mock/fake слой. Экран уже готов к замене на реальные API без смены структуры UI.",
                                tone = MessageTone.Neutral
                            )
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
                    if (uiState.routeType != null) {
                        item {
                            AppMessageCard(
                                message = when (uiState.routeType) {
                                    RouteType.WATER ->
                                        "Тип маршрута: водный. Карточка показывает параметры волн даже если по части источников данных нет."
                                    RouteType.HIKING ->
                                        "Тип маршрута: пеший / автономный. Волновые параметры для такого маршрута не отображаются."
                                },
                                tone = MessageTone.Info
                            )
                        }
                    }
                    if (uiState.hasPartialData) {
                        item {
                            AppMessageCard(
                                message = uiState.partialDataMessage
                                    ?: "Часть погодных параметров недоступна. Экран показывает только сохраненные значения и не скрывает прогноз целиком.",
                                tone = MessageTone.Warning
                            )
                        }
                    }
                    item {
                        AppMessageCard(
                            message = if (uiState.useImperialUnits) {
                                "Погодные значения показаны в mph / °F."
                            } else {
                                "Погодные значения показаны в м/с / °C."
                            },
                            tone = MessageTone.Info
                        )
                    }

                    if (aggregated != null) {
                        item {
                            AppSectionCard(
                                title = "Агрегированный результат",
                                subtitle = "Источник: ${aggregated.sourceName ?: "—"} (${aggregated.sourceType})"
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
                            Text(
                                text = "Агрегированный прогноз отсутствует",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    item {
                        AppSectionCard(
                            title = "Объяснение статуса"
                        ) {
                            Text(
                                text = uiState.statusExplanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (uiState.sourceForecasts.isNotEmpty()) {
                        item {
                            Text(
                                text = "Источники прогноза (${uiState.sourceForecasts.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(uiState.sourceForecasts.size) { index ->
                            SourceForecastCard(
                                forecast = uiState.sourceForecasts[index],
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
        WeatherField("Температура", formatTemperature(forecast.temperatureC, useImperialUnits))
        WeatherField("Скорость ветра", formatWindSpeed(forecast.windSpeedMs, useImperialUnits))
        WeatherField("Направление ветра", "${forecast.windDirectionDeg}° (${directionLabel(forecast.windDirectionDeg)})")
        WeatherField("Вероятность осадков", "${forecast.precipitationProbabilityPct}%")
        WeatherField(
            "Интенсивность осадков",
            formatPrecipitationIntensity(forecast.precipitationIntensityMmH, useImperialUnits)
        )
        WeatherField("Давление", formatPressure(forecast.pressureHpa))
        if (routeType == RouteType.WATER) {
            WeatherField("Высота волн", formatWaveHeight(forecast.waveHeightM, useImperialUnits))
            WeatherField("Период волнения", formatWavePeriod(forecast.wavePeriodSeconds))
        }
        WeatherField("Время прогноза", formatTimestamp(forecast.forecastTime))
        WeatherField("Последнее обновление", formatTimestamp(forecast.lastUpdated))
    }
}

@Composable
private fun SourceForecastCard(
    forecast: WeatherForecast,
    routeType: RouteType?,
    useImperialUnits: Boolean,
    modifier: Modifier = Modifier
) {
    AppSectionCard(
        title = forecast.sourceName ?: "Источник",
        subtitle = "${forecast.sourceType} · обновлено ${formatTimestamp(forecast.lastUpdated)}",
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            WeatherStatusBadge(
                status = forecast.conditionStatus,
                includePrefix = true
            )
            Text(
                text = "Температура: ${formatTemperature(forecast.temperatureC, useImperialUnits)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Ветер: ${formatWindSpeed(forecast.windSpeedMs, useImperialUnits)} · ${forecast.windDirectionDeg}° (${directionLabel(forecast.windDirectionDeg)})",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Осадки: ${forecast.precipitationProbabilityPct}% · ${formatPrecipitationIntensity(forecast.precipitationIntensityMmH, useImperialUnits)}",
                style = MaterialTheme.typography.bodySmall
            )
            if (routeType == RouteType.WATER) {
                Text(
                    text = "Волны: ${formatWaveHeight(forecast.waveHeightM, useImperialUnits)} · период ${formatWavePeriod(forecast.wavePeriodSeconds)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = WeatherStatusExplainer.explainOrFallback(forecast),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (forecast.isPartialData) {
                Text(
                    text = forecast.partialDataExplanation
                        ?: "Часть параметров этого источника недоступна.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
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
                    sourceName = "Mock Aggregator",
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
            onRetry = {}
        )
    }
}
