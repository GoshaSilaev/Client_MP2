package com.example.myapplication.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.ui.format.displayLabel

enum class MessageTone {
    Info,
    Success,
    Warning,
    Error,
    Neutral
}

data class RouteSketchMarker(
    val point: GeoPoint,
    val status: WeatherConditionStatus? = null,
    val isSelected: Boolean = false
)

@Composable
fun AppSectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
fun AppMessageCard(
    message: String,
    tone: MessageTone,
    modifier: Modifier = Modifier
) {
    val (container, contentColor) = when (tone) {
        MessageTone.Info -> Color(0xFFDCEBFF) to Color(0xFF0F3E74)
        MessageTone.Success -> Color(0xFFDDF4E4) to Color(0xFF164B2B)
        MessageTone.Warning -> Color(0xFFFFF1CF) to Color(0xFF6A4C00)
        MessageTone.Error -> Color(0xFFFFE2E0) to Color(0xFF8A1C18)
        MessageTone.Neutral -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

@Composable
fun AppEmptyState(
    title: String,
    message: String,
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
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp)
        )
        if (actionText != null && onAction != null) {
            Button(
                onClick = onAction,
                modifier = Modifier.padding(top = 18.dp)
            ) {
                Text(actionText)
            }
        }
    }
}

@Composable
fun MetricBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
fun LabelValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun WeatherStatusBadge(
    status: WeatherConditionStatus?,
    modifier: Modifier = Modifier,
    includePrefix: Boolean = false
) {
    val label = status?.displayLabel() ?: "Нет данных"
    val (backgroundColor, textColor, icon) = when (status) {
        WeatherConditionStatus.FAVORABLE -> Triple(Color(0xFFDDF4E4), Color(0xFF164B2B), "✅")
        WeatherConditionStatus.ATTENTION -> Triple(Color(0xFFFFF1CF), Color(0xFF6A4C00), "⚠️")
        WeatherConditionStatus.DANGEROUS -> Triple(Color(0xFFFFE2E0), Color(0xFF8A1C18), "🚨")
        null -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "❓")
    }

    Row(
        modifier = modifier
            .background(backgroundColor, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = icon)
        Text(
            text = if (includePrefix) "Статус: $label" else label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor
        )
    }
}

@Composable
fun RouteMapPlaceholderCard(
    subtitle: String,
    details: String?,
    geometryPreview: List<String>,
    modifier: Modifier = Modifier,
    geoPoints: List<GeoPoint> = emptyList(),
    markers: List<RouteSketchMarker> = emptyList(),
    footer: String = "Линия маршрута помогает разместить остановки и прогноз."
) {
    AppSectionCard(
        title = "Линия маршрута",
        subtitle = subtitle,
        modifier = modifier
    ) {
        if (!details.isNullOrBlank()) {
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        RouteSketchMap(
            geoPoints = geoPoints,
            markers = markers,
            modifier = Modifier.fillMaxWidth()
        )
        if (geometryPreview.isEmpty()) {
            Text(
                text = "Линия пока не задана. Добавь точки, чтобы собрать маршрут.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            geometryPreview.forEachIndexed { index, line ->
                Text(
                    text = "${index + 1}. $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = footer,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
fun RouteSketchMap(
    geoPoints: List<GeoPoint>,
    markers: List<RouteSketchMarker>,
    modifier: Modifier = Modifier,
    height: Dp = 150.dp
) {
    val containerColor = MaterialTheme.colorScheme.surfaceVariant
    val lineColor = MaterialTheme.colorScheme.primary
    val pointColor = MaterialTheme.colorScheme.tertiary
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val selectedRingColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .height(height)
            .background(
                color = containerColor,
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            clipRect {
                drawRoundRect(
                    color = borderColor,
                    style = Stroke(width = 2f)
                )

                val allPoints = buildList {
                    addAll(geoPoints)
                    addAll(markers.map { marker -> marker.point })
                }
                if (allPoints.isEmpty()) return@Canvas

                val left = allPoints.minOf { point -> point.longitude.toFloat() }
                val right = allPoints.maxOf { point -> point.longitude.toFloat() }
                val top = allPoints.maxOf { point -> point.latitude.toFloat() }
                val bottom = allPoints.minOf { point -> point.latitude.toFloat() }

                val horizontalSpan = (right - left).takeIf { span -> span > 0f } ?: 1f
                val verticalSpan = (top - bottom).takeIf { span -> span > 0f } ?: 1f
                val padding = 14f
                val usableWidth = size.width - padding * 2
                val usableHeight = size.height - padding * 2

                val points = geoPoints.map { point ->
                    val x = padding + ((point.longitude.toFloat() - left) / horizontalSpan) * usableWidth
                    val y = padding + ((top - point.latitude.toFloat()) / verticalSpan) * usableHeight
                    androidx.compose.ui.geometry.Offset(x, y)
                }

                if (points.size > 1) {
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { point ->
                            lineTo(point.x, point.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }

                points.forEachIndexed { index, point ->
                    val radius = when (index) {
                        0 -> 8f
                        points.lastIndex -> 7f
                        else -> 6f
                    }
                    drawCircle(
                        color = if (index == 0) lineColor else pointColor,
                        radius = radius,
                        center = point,
                        style = Fill
                    )
                }

                markers.forEach { marker ->
                    val point = marker.point
                    val x = padding + ((point.longitude.toFloat() - left) / horizontalSpan) * usableWidth
                    val y = padding + ((top - point.latitude.toFloat()) / verticalSpan) * usableHeight
                    val center = androidx.compose.ui.geometry.Offset(x, y)
                    if (marker.isSelected) {
                        drawCircle(
                            color = selectedRingColor,
                            radius = 11f,
                            center = center,
                            style = Stroke(width = 3f)
                        )
                    }
                    drawCircle(
                        color = markerColor(marker.status, pointColor),
                        radius = if (marker.isSelected) 7f else 6f,
                        center = center,
                        style = Fill
                    )
                    if (marker.status == WeatherConditionStatus.ATTENTION ||
                        marker.status == WeatherConditionStatus.DANGEROUS
                    ) {
                        drawCircle(
                            color = markerColor(marker.status, pointColor),
                            radius = 8f,
                            center = center.copy(y = center.y - 16f),
                            style = Fill
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 3f,
                            center = center.copy(y = center.y - 16f),
                            style = Fill
                        )
                    }
                }
            }
        }
    }
}

private fun markerColor(
    status: WeatherConditionStatus?,
    fallback: Color
): Color {
    return when (status) {
        WeatherConditionStatus.FAVORABLE -> Color(0xFF1E8E3E)
        WeatherConditionStatus.ATTENTION -> Color(0xFFD09100)
        WeatherConditionStatus.DANGEROUS -> Color(0xFFC62828)
        null -> fallback
    }
}

@Composable
fun RetryState(
    title: String,
    message: String,
    actionText: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppEmptyState(
        title = title,
        message = message,
        actionText = actionText,
        onAction = onAction,
        modifier = modifier
    )
}

@Composable
fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Text(text)
    }
}
