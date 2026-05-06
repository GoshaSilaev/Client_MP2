package com.example.myapplication.feature.waypoints.list

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.model.Waypoint
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.formatGeoPoint
import com.example.myapplication.ui.format.formatTimestampRangeOrDash
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaypointsListScreen(
    uiState: WaypointsListUiState,
    onBack: () -> Unit,
    onDeleteWaypoint: (String) -> Unit,
    onEditWaypoint: (String) -> Unit,
    onOpenWeather: (String) -> Unit,
    onRetry: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val title = when (uiState) {
                        is WaypointsListUiState.Content -> uiState.routeName
                        is WaypointsListUiState.Empty -> uiState.routeName
                        else -> "Точки маршрута"
                    }
                    Text(title)
                },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            WaypointsListUiState.Loading -> {
                AppEmptyState(
                    title = "Точки загружаются",
                    message = "Открываем точки маршрута с прогнозом.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WaypointsListUiState.Error -> {
                RetryState(
                    title = "Не удалось открыть точки маршрута",
                    message = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WaypointsListUiState.Empty -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp)
                ) {
                    AppSectionCard(
                        title = "Линия маршрута",
                        subtitle = uiState.routeName,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (uiState.routeGeometry.isNotEmpty()) {
                                "Линия готова. Отметь нужные точки остановками в редакторе маршрута."
                            } else {
                                "Сначала задай точки маршрута в редакторе."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AppEmptyState(
                        title = "Остановок пока нет",
                        message = "Открой редактор маршрута и отметь нужные точки галочкой «Остановка для прогноза».",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            is WaypointsListUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppSectionCard(
                        title = "Остановки",
                        subtitle = uiState.routeName,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Здесь только отмеченные точки стоянки. Маршрут и карта доступны на карточке маршрута и главном экране.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    uiState.waypoints.forEach { item ->
                        WaypointCard(
                            item = item,
                            onEdit = { onEditWaypoint(item.waypoint.id) },
                            onWeather = { onOpenWeather(item.waypoint.id) },
                            onDelete = { onDeleteWaypoint(item.waypoint.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WaypointCard(
    item: WaypointListItem,
    onEdit: () -> Unit,
    onWeather: () -> Unit,
    onDelete: () -> Unit
) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "${item.waypoint.orderIndex + 1}. ${item.waypoint.pointName}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Место: ${formatGeoPoint(GeoPoint(item.waypoint.latitude, item.waypoint.longitude))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Время стоянки: ${
                    formatTimestampRangeOrDash(
                        item.waypoint.estimatedArrivalTime,
                        item.waypoint.estimatedDepartureTime
                    )
                }",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WeatherStatusBadge(status = item.quickStatus, includePrefix = true)
            if (!item.statusErrorMessage.isNullOrBlank()) {
                AppMessageCard(
                    message = item.statusErrorMessage,
                    tone = MessageTone.Warning
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onWeather, modifier = Modifier.weight(1f)) {
                    Text("Прогноз")
                }
                TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("Время")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                    Text("Убрать остановку")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WaypointsListPreview() {
    MyApplicationTheme {
        WaypointsListScreen(
            uiState = WaypointsListUiState.Content(
                routeId = "route-1",
                routeName = "Карельский трек",
                waypoints = listOf(
                    WaypointListItem(
                        waypoint = Waypoint(
                            id = "wp-1",
                            routeId = "route-1",
                            latitude = 61.7865,
                            longitude = 34.3469,
                            pointName = "Старт",
                            estimatedArrivalTime = System.currentTimeMillis(),
                            orderIndex = 0
                        ),
                        quickStatus = WeatherConditionStatus.FAVORABLE
                    )
                )
            ),
            onBack = {},
            onDeleteWaypoint = {},
            onEditWaypoint = {},
            onOpenWeather = {},
            onRetry = {}
        )
    }
}
