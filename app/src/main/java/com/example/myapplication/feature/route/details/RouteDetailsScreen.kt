package com.example.myapplication.feature.route.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.Route
import com.example.myapplication.model.Waypoint
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.MetricBadge
import com.example.myapplication.ui.components.OsmRouteMap
import com.example.myapplication.ui.components.OsmRouteMarker
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.SecondaryActionButton
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.displayLabel
import com.example.myapplication.ui.format.formatDistanceKm
import com.example.myapplication.ui.format.formatGeoPoint
import com.example.myapplication.ui.format.formatTimestamp
import com.example.myapplication.ui.format.formatTimestampOrDash
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteDetailsScreen(
    uiState: RouteDetailsUiState,
    onBack: () -> Unit,
    onOpenRouteEdit: (String) -> Unit,
    onOpenWaypoints: (String) -> Unit,
    onOpenRouteForecast: (String) -> Unit,
    onRequestForecast: () -> Unit,
    onRetry: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Маршрут") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            RouteDetailsUiState.Loading -> {
                AppEmptyState(
                    title = "Маршрут загружается",
                    message = "Загружаем карту, ключевые точки и последнее состояние прогноза.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is RouteDetailsUiState.Error -> {
                RetryState(
                    title = "Не удалось открыть маршрут",
                    message = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is RouteDetailsUiState.Content -> {
                val mapMarkers = remember(uiState.waypoints, uiState.waypointStatuses) {
                    uiState.waypoints.map { waypoint ->
                        OsmRouteMarker(
                            id = waypoint.id,
                            latitude = waypoint.latitude,
                            longitude = waypoint.longitude,
                            title = waypoint.pointName,
                            status = uiState.waypointStatuses[waypoint.id]
                        )
                    }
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
                            text = uiState.route.routeName,
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    item {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricBadge(uiState.route.routeType.displayLabel())
                            MetricBadge("Ключевых точек: ${uiState.waypoints.size}")
                            MetricBadge("Дистанция: ${formatDistanceKm(uiState.route.totalDistance)}")
                            if (uiState.isWeatherStale) {
                                MetricBadge("Прогноз устарел")
                            }
                            if (uiState.weatherStatus != null) {
                                WeatherStatusBadge(
                                    status = uiState.weatherStatus,
                                    includePrefix = true
                                )
                            } else {
                                MetricBadge("Нет прогноза")
                            }
                            if (!uiState.weatherSummary.isNullOrBlank()) {
                                Text(
                                    text = "Сводка: ${uiState.weatherSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item {
                        AppSectionCard(
                            title = "Карта маршрута",
                            subtitle = "Обновлено ${formatTimestamp(uiState.route.updatedAt)} · ключевых точек: ${uiState.waypoints.size}"
                        ) {
                            OsmRouteMap(
                                route = uiState.route,
                                markers = mapMarkers,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = when {
                                    uiState.route.geometry.isNotEmpty() && uiState.waypoints.isNotEmpty() ->
                                        "На карте показаны линия маршрута и ключевые точки."
                                    uiState.route.geometry.isNotEmpty() ->
                                        "На карте показана линия маршрута."
                                    uiState.waypoints.isNotEmpty() ->
                                        "На карте показаны ключевые точки."
                                    else -> "Маршрут пока без геометрии и ключевых точек."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (uiState.infoMessage != null) {
                        item {
                            AppMessageCard(
                                message = uiState.infoMessage,
                                tone = MessageTone.Success
                            )
                        }
                    }
                    item {
                        AppSectionCard(
                            title = "Быстрые действия",
                            subtitle = "Переход к точкам, редактированию и прогнозу."
                        ) {
                            Button(
                                onClick = { onOpenWaypoints(uiState.route.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("К ключевым точкам")
                            }
                            SecondaryActionButton(
                                text = "Редактировать маршрут",
                                onClick = { onOpenRouteEdit(uiState.route.id) }
                            )
                            SecondaryActionButton(
                                text = "Открыть прогноз по маршруту",
                                onClick = { onOpenRouteForecast(uiState.route.id) }
                            )
                            OutlinedButton(
                                onClick = onRequestForecast,
                                enabled = !uiState.isForecastRequestInProgress,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (uiState.isForecastRequestInProgress) {
                                        "Обновление прогноза..."
                                    } else {
                                        "Обновить прогноз"
                                    }
                                )
                            }
                        }
                    }
                    item {
                        AppSectionCard(
                            title = "Ключевые точки",
                            subtitle = "Первые точки маршрута и время прохождения."
                        ) {
                            if (uiState.waypoints.isEmpty()) {
                                Text(
                                    text = "Точки пока не добавлены. Начни со списка ключевых точек.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(uiState.waypoints.take(3), key = { it.id }) { waypoint ->
                        AppSectionCard(
                            title = "${waypoint.orderIndex + 1}. ${waypoint.pointName}",
                            subtitle = "Время прохождения: ${formatTimestampOrDash(waypoint.estimatedArrivalTime)}"
                        ) {
                            Text(
                                text = "Координаты: ${formatGeoPoint(com.example.myapplication.model.GeoPoint(waypoint.latitude, waypoint.longitude))}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (uiState.waypoints.size > 3) {
                        item {
                            AppMessageCard(
                                message = "Показаны первые 3 точки из ${uiState.waypoints.size}. Полный список доступен на экране ключевых точек.",
                                tone = MessageTone.Info
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RouteDetailsPreview() {
    MyApplicationTheme {
        RouteDetailsScreen(
            uiState = RouteDetailsUiState.Content(
                route = Route(
                    id = "route-1",
                    userId = "u",
                    routeName = "Карельский трек",
                    geometry = emptyList(),
                    totalDistance = 12.7,
                    createdAt = 0L,
                    updatedAt = 0L
                ),
                waypoints = listOf(
                    Waypoint(
                        id = "wp-1",
                        routeId = "route-1",
                        latitude = 61.7865,
                        longitude = 34.3469,
                        pointName = "Старт",
                        estimatedArrivalTime = null,
                        orderIndex = 0
                    ),
                    Waypoint(
                        id = "wp-2",
                        routeId = "route-1",
                        latitude = 61.7921,
                        longitude = 34.4022,
                        pointName = "Смотровая точка",
                        estimatedArrivalTime = null,
                        orderIndex = 1
                    )
                ),
                weatherStatus = com.example.myapplication.model.WeatherConditionStatus.ATTENTION,
                weatherSummary = "Часть точек с устаревшим прогнозом",
                isWeatherStale = true,
                waypointStatuses = mapOf(
                    "wp-1" to com.example.myapplication.model.WeatherConditionStatus.FAVORABLE,
                    "wp-2" to com.example.myapplication.model.WeatherConditionStatus.ATTENTION
                )
            ),
            onBack = {},
            onOpenRouteEdit = {},
            onOpenWaypoints = {},
            onOpenRouteForecast = {},
            onRequestForecast = {},
            onRetry = {}
        )
    }
}
