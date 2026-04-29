package com.example.myapplication.feature.weather.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.SecondaryActionButton
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.formatPressure
import com.example.myapplication.ui.format.formatPrecipitationIntensity
import com.example.myapplication.ui.format.formatPercent
import com.example.myapplication.ui.format.formatTemperature
import com.example.myapplication.ui.format.formatTimestamp
import com.example.myapplication.ui.format.formatTimestampOrDash
import com.example.myapplication.ui.format.formatWaveHeight
import com.example.myapplication.ui.format.formatWavePeriod
import com.example.myapplication.ui.format.formatWindSpeed
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteForecastScreen(
    uiState: RouteForecastUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenWaypointForecastDetails: (String) -> Unit,
    onRetry: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Прогноз по маршруту") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            RouteForecastUiState.Loading -> {
                AppEmptyState(
                    title = "Прогноз загружается",
                    message = "Собираем прогноз по всем ключевым точкам.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is RouteForecastUiState.Error -> {
                RetryState(
                    title = "Не удалось открыть прогноз",
                    message = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is RouteForecastUiState.Empty -> {
                AppEmptyState(
                    title = "Прогноз пока пуст",
                    message = "Для маршрута \"${uiState.routeName}\" еще нет ключевых точек с указанным временем прохождения.",
                    actionText = "Обновить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is RouteForecastUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Text(
                        text = uiState.routeName,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRefresh,
                            enabled = !uiState.isRefreshing,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (uiState.isRefreshing) "Обновление..." else "Обновить прогноз")
                        }
                        SecondaryActionButton(
                            text = "Перезагрузить",
                            onClick = onRetry,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AppMessageCard(
                        message = if (uiState.useImperialUnits) {
                            "Погодные значения показаны в mph / °F согласно локальным настройкам."
                        } else {
                            "Погодные значения показаны в м/с / °C. Переключатель лежит в настройках."
                        },
                        tone = MessageTone.Neutral,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    AppMessageCard(
                        message = when (uiState.routeType) {
                            RouteType.WATER ->
                                "Тип маршрута: водный. Карточки показывают и параметры волн. Если данных нет, увидишь \"Нет данных\"."
                            RouteType.HIKING ->
                                "Тип маршрута: пеший / автономный. Волновые параметры для такого маршрута не показываются."
                        },
                        tone = MessageTone.Info,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    if (!uiState.infoMessage.isNullOrBlank()) {
                        AppMessageCard(
                            message = uiState.infoMessage,
                            tone = MessageTone.Info,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    if (!uiState.errorMessage.isNullOrBlank()) {
                        AppMessageCard(
                            message = uiState.errorMessage,
                            tone = MessageTone.Error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = uiState.items,
                            key = { item -> item.waypointId }
                        ) { item ->
                            RouteForecastCard(
                                item = item,
                                routeType = uiState.routeType,
                                useImperialUnits = uiState.useImperialUnits,
                                onOpenDetails = { onOpenWaypointForecastDetails(item.waypointId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteForecastCard(
    item: RouteForecastItem,
    routeType: RouteType,
    useImperialUnits: Boolean,
    onOpenDetails: () -> Unit
) {
    AppSectionCard(
        title = item.pointName,
        subtitle = "ETA: ${formatTimestampOrDash(item.estimatedArrivalTime)} · источников: ${item.sourceCount}"
    ) {
        if (item.isStale && !item.message.isNullOrBlank()) {
            AppMessageCard(
                message = item.message,
                tone = MessageTone.Warning
            )
        } else if (!item.message.isNullOrBlank()) {
            AppMessageCard(
                message = item.message,
                tone = MessageTone.Info
            )
        }
        if (item.hasPartialData) {
            AppMessageCard(
                message = item.partialDataMessage
                    ?: "Часть параметров прогноза недоступна. Карточка показывает только полученные значения.",
                tone = MessageTone.Warning
            )
        }

        val aggregated = item.aggregatedForecast
        if (aggregated == null) {
            AppMessageCard(
                message = "Агрегированный прогноз пока отсутствует. Можно открыть точку и проверить отдельные источники.",
                tone = MessageTone.Warning
            )
        } else {
            WeatherStatusBadge(
                status = aggregated.conditionStatus,
                includePrefix = true
            )
            ForecastRow("Температура", formatTemperature(aggregated.temperatureC, useImperialUnits))
            ForecastRow("Ветер", formatWindSpeed(aggregated.windSpeedMs, useImperialUnits))
            ForecastRow("Вероятность осадков", formatPercent(aggregated.precipitationProbabilityPct))
            ForecastRow("Интенсивность", formatPrecipitationIntensity(aggregated.precipitationIntensityMmH, useImperialUnits))
            ForecastRow("Давление", formatPressure(aggregated.pressureHpa))
            if (routeType == RouteType.WATER) {
                ForecastRow("Высота волн", formatWaveHeight(aggregated.waveHeightM, useImperialUnits))
                ForecastRow("Период волнения", formatWavePeriod(aggregated.wavePeriodSeconds))
            }
            ForecastRow("Источник", aggregated.sourceName ?: "—")
            ForecastRow("Тип результата", aggregated.sourceType)
            ForecastRow("Время прогноза", formatTimestamp(aggregated.forecastTime))
            ForecastRow("Обновлено", formatTimestamp(aggregated.lastUpdated))
            Text(
                text = item.statusExplanation ?: "Пояснение статуса пока не получено",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TextButton(
            onClick = onOpenDetails,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Подробно по точке")
        }
    }
}

@Composable
private fun ForecastRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RouteForecastPreview() {
    MyApplicationTheme {
        RouteForecastScreen(
            uiState = RouteForecastUiState.Content(
                routeId = "route-1",
                routeName = "Карельский трек",
                routeType = RouteType.WATER,
                items = listOf(
                    RouteForecastItem(
                        waypointId = "wp-1",
                        pointName = "Старт",
                        estimatedArrivalTime = System.currentTimeMillis() + 3_600_000,
                        sourceCount = 3,
                        isStale = true,
                        message = "Показан последний сохраненный прогноз.",
                        aggregatedForecast = WeatherForecast(
                            id = "wf-1",
                            waypointId = "wp-1",
                            forecastTime = System.currentTimeMillis() + 3_600_000,
                            temperatureC = 12.4,
                            windSpeedMs = 9.1,
                            windDirectionDeg = 120,
                            precipitationProbabilityPct = 41,
                            precipitationIntensityMmH = 1.2,
                            pressureHpa = 1013.0,
                            waveHeightM = 1.4,
                            wavePeriodSeconds = 4.8,
                            sourceType = "AGGREGATED",
                            sourceName = "Mock Aggregator",
                            lastUpdated = System.currentTimeMillis(),
                            conditionStatus = WeatherConditionStatus.ATTENTION
                        )
                    )
                )
            ),
            onBack = {},
            onRefresh = {},
            onOpenWaypointForecastDetails = {},
            onRetry = {}
        )
    }
}
