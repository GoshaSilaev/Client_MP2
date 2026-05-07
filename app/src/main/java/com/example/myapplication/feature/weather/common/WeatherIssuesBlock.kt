package com.example.myapplication.feature.weather.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.WeatherForecast
import com.example.myapplication.model.hasForecastWindow
import com.example.myapplication.ui.format.formatPrecipitationIntensity
import com.example.myapplication.ui.format.formatPercent
import com.example.myapplication.ui.format.formatTimestamp
import com.example.myapplication.ui.format.formatWaveHeight
import com.example.myapplication.ui.format.formatWavePeriod
import com.example.myapplication.ui.format.formatWindSpeed

data class WeatherIssueUi(
    val title: String,
    val details: String,
    val status: WeatherConditionStatus
)

@Composable
fun WeatherIssuesBlock(
    forecast: WeatherForecast,
    useImperialUnits: Boolean,
    modifier: Modifier = Modifier
) {
    if (forecast.conditionStatus == WeatherConditionStatus.FAVORABLE) return

    val issues = remember(forecast, useImperialUnits) {
        buildWeatherIssueUi(forecast, useImperialUnits)
    }
    if (issues.isEmpty()) return

    val hasWindow = forecast.hasForecastWindow()
    val issueTime = forecast.worstForecastTime ?: forecast.forecastTime

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Проблемы погоды",
            style = MaterialTheme.typography.titleSmall
        )
        issues.forEachIndexed { index, issue ->
            if (index > 0) HorizontalDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "${issue.status.displayIssueLabel()}: ${issue.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = issue.status.issueColor()
                )
                Text(
                    text = issue.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasWindow) {
                    Text(
                        text = "Ожидается около ${formatTimestamp(issueTime)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

fun buildWeatherIssueUi(
    forecast: WeatherForecast,
    useImperialUnits: Boolean
): List<WeatherIssueUi> {
    val issues = mutableListOf<WeatherIssueUi>()
    val hasWindow = forecast.hasForecastWindow()

    val windSpeed = if (hasWindow) {
        forecast.windSpeedMaxMs ?: forecast.windSpeedMs
    } else {
        forecast.windSpeedMs
    }
    when {
        windSpeed != null && windSpeed > 17.0 -> {
            issues += WeatherIssueUi(
                title = "Сильный ветер",
                details = "Ветер ${formatWindSpeed(windSpeed, useImperialUnits)}. Опасный порог: > 17 м/с.",
                status = WeatherConditionStatus.DANGEROUS
            )
        }
        windSpeed != null && windSpeed > 12.0 -> {
            issues += WeatherIssueUi(
                title = "Усиление ветра",
                details = "Ветер ${formatWindSpeed(windSpeed, useImperialUnits)}. Порог внимания: > 12 м/с.",
                status = WeatherConditionStatus.ATTENTION
            )
        }
    }

    val precipitationIntensity = if (hasWindow) {
        forecast.precipitationIntensityMaxMmH ?: forecast.precipitationIntensityMmH
    } else {
        forecast.precipitationIntensityMmH
    }
    if (precipitationIntensity != null && precipitationIntensity > 15.0) {
        issues += WeatherIssueUi(
            title = "Сильные осадки",
            details = "Интенсивность ${formatPrecipitationIntensity(precipitationIntensity, useImperialUnits)}. Порог внимания: > 15 мм/ч.",
            status = WeatherConditionStatus.ATTENTION
        )
    }

    val precipitationProbability = if (hasWindow) {
        forecast.precipitationProbabilityMaxPct ?: forecast.precipitationProbabilityPct
    } else {
        forecast.precipitationProbabilityPct
    }
    if (precipitationProbability != null && precipitationProbability > 70) {
        issues += WeatherIssueUi(
            title = "Высокая вероятность осадков",
            details = "Вероятность ${formatPercent(precipitationProbability)}. Порог внимания: > 70%.",
            status = WeatherConditionStatus.ATTENTION
        )
    }

    val waveHeight = forecast.waveHeightM
    when {
        waveHeight != null && waveHeight > 2.2 -> {
            issues += WeatherIssueUi(
                title = "Высокие волны",
                details = "Высота ${formatWaveHeight(waveHeight, useImperialUnits)}. Опасный порог: > 2.2 м.",
                status = WeatherConditionStatus.DANGEROUS
            )
        }
        waveHeight != null && waveHeight > 1.2 -> {
            issues += WeatherIssueUi(
                title = "Заметное волнение",
                details = "Высота ${formatWaveHeight(waveHeight, useImperialUnits)}. Порог внимания: > 1.2 м.",
                status = WeatherConditionStatus.ATTENTION
            )
        }
    }

    val wavePeriod = forecast.wavePeriodSeconds
    when {
        wavePeriod != null && wavePeriod > 5.8 -> {
            issues += WeatherIssueUi(
                title = "Опасный период волнения",
                details = "Период ${formatWavePeriod(wavePeriod)}. Опасный порог: > 5.8 с.",
                status = WeatherConditionStatus.DANGEROUS
            )
        }
        wavePeriod != null && wavePeriod > 4.5 -> {
            issues += WeatherIssueUi(
                title = "Повышенный период волнения",
                details = "Период ${formatWavePeriod(wavePeriod)}. Порог внимания: > 4.5 с.",
                status = WeatherConditionStatus.ATTENTION
            )
        }
    }

    if (issues.isEmpty() && forecast.conditionStatus != WeatherConditionStatus.FAVORABLE) {
        issues += WeatherIssueUi(
            title = "Неблагоприятный статус",
            details = "Источник отметил прогноз как неблагоприятный. Проверь параметры выше.",
            status = forecast.conditionStatus
        )
    }

    return issues
}

private fun WeatherConditionStatus.displayIssueLabel(): String {
    return when (this) {
        WeatherConditionStatus.FAVORABLE -> "Норма"
        WeatherConditionStatus.ATTENTION -> "Внимание"
        WeatherConditionStatus.DANGEROUS -> "Опасно"
    }
}

@Composable
private fun WeatherConditionStatus.issueColor() = when (this) {
    WeatherConditionStatus.FAVORABLE -> MaterialTheme.colorScheme.onSurface
    WeatherConditionStatus.ATTENTION -> MaterialTheme.colorScheme.tertiary
    WeatherConditionStatus.DANGEROUS -> MaterialTheme.colorScheme.error
}
