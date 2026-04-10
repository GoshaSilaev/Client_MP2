package com.example.myapplication.feature.weather.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.ui.theme.MyApplicationTheme
import java.text.DateFormat
import java.util.Date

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
                CenterState(
                    text = "Загрузка mock-прогноза...",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WeatherDetailsUiState.Empty -> {
                CenterState(
                    text = "Для точки \"${uiState.waypointName}\" нет данных прогноза",
                    actionText = "Обновить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WeatherDetailsUiState.Error -> {
                CenterState(
                    text = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WeatherDetailsUiState.Content -> {
                val forecast = uiState.forecast
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp)
                ) {
                    Text(
                        text = uiState.waypointName,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Источник: ${forecast.sourceName} (${forecast.sourceType})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )

                    StatusBadge(
                        status = forecast.conditionStatus,
                        modifier = Modifier.padding(top = 14.dp)
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            WeatherField("Температура", "${forecast.temperatureC.format1()} °C")
                            WeatherField("Скорость ветра", "${forecast.windSpeedMs.format1()} м/с")
                            WeatherField("Направление ветра", "${forecast.windDirectionDeg}° (${directionLabel(forecast.windDirectionDeg)})")
                            WeatherField("Вероятность осадков", "${forecast.precipitationProbabilityPct}%")
                            WeatherField(
                                "Интенсивность осадков",
                                forecast.precipitationIntensityMmH?.let { "${it.format1()} мм/ч" } ?: "нет данных"
                            )
                            WeatherField("Давление", "${forecast.pressureHpa.format1()} гПа")
                            WeatherField("Высота волн", "— (placeholder)")
                            WeatherField("Период волнения", "— (placeholder)")
                            WeatherField("Время прогноза", formatTimestamp(forecast.forecastTime))
                            WeatherField("Последнее обновление", formatTimestamp(forecast.lastUpdated))
                        }
                    }
                }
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

@Composable
private fun StatusBadge(
    status: WeatherConditionStatus,
    modifier: Modifier = Modifier
) {
    val (label, backgroundColor, textColor) = when (status) {
        WeatherConditionStatus.FAVORABLE -> Triple("Благоприятно", Color(0xFFDFF3E3), Color(0xFF1B5E20))
        WeatherConditionStatus.ATTENTION -> Triple("Внимание", Color(0xFFFFF4D6), Color(0xFF8D6E00))
        WeatherConditionStatus.DANGEROUS -> Triple("Опасно", Color(0xFFFFE0E0), Color(0xFFB71C1C))
    }

    Row(
        modifier = modifier
            .background(backgroundColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Статус условий: $label",
            color = textColor,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun CenterState(
    text: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
        if (actionText != null && onAction != null) {
            Button(onClick = onAction, modifier = Modifier.padding(top = 14.dp)) {
                Text(actionText)
            }
        }
    }
}

private fun formatTimestamp(timestamp: Long): String {
    return DateFormat.getDateTimeInstance(
        DateFormat.SHORT,
        DateFormat.SHORT
    ).format(Date(timestamp))
}

private fun Double.format1(): String = "%.1f".format(this)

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
                forecast = WeatherForecast(
                    id = "wf-1",
                    waypointId = "wp-1",
                    forecastTime = System.currentTimeMillis() + 3_600_000,
                    temperatureC = 12.6,
                    windSpeedMs = 5.8,
                    windDirectionDeg = 122,
                    precipitationProbabilityPct = 40,
                    precipitationIntensityMmH = 1.2,
                    pressureHpa = 1011.3,
                    sourceType = "mock",
                    sourceName = "DemoWeatherEngine",
                    lastUpdated = System.currentTimeMillis(),
                    conditionStatus = WeatherConditionStatus.ATTENTION
                )
            ),
            onBack = {},
            onRetry = {}
        )
    }
}
