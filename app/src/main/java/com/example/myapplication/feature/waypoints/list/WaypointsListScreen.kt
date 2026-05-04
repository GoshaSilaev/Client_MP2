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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.myapplication.ui.components.OsmRouteMap
import com.example.myapplication.ui.components.OsmRouteMarker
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
    onSelectWaypoint: (String) -> Unit,
    onFocusSelectedWaypoint: () -> Unit,
    onShowRouteOverview: () -> Unit,
    onOpenSelectedWaypointOnMap: () -> Unit,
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
                        OsmRouteMap(
                            route = null,
                            routeGeometry = uiState.routeGeometry,
                            markers = emptyList()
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
                val selectedWaypoint = uiState.waypoints.firstOrNull {
                    it.waypoint.id == uiState.selectedWaypointId
                }?.waypoint
                val mapMarkers = remember(uiState.waypoints, uiState.selectedWaypointId) {
                    uiState.waypoints.map { item ->
                        OsmRouteMarker(
                            id = item.waypoint.id,
                            latitude = item.waypoint.latitude,
                            longitude = item.waypoint.longitude,
                            title = item.waypoint.pointName,
                            status = item.quickStatus
                        )
                    }
                }
                val focusedMarkerId = selectedWaypoint
                    ?.takeIf { uiState.isFocusedOnSelection }
                    ?.id

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppSectionCard(
                        title = "Маршрут и остановки",
                        subtitle = uiState.routeName,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = selectedWaypoint?.let {
                                if (uiState.isFocusedOnSelection) {
                                    "Фокус на остановке: ${formatGeoPoint(GeoPoint(it.latitude, it.longitude))}"
                                } else {
                                    "Выбрана остановка: ${formatGeoPoint(GeoPoint(it.latitude, it.longitude))}"
                                }
                            } ?: "Выбери отмеченную точку, чтобы проверить место и прогноз.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (selectedWaypoint != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onShowRouteOverview,
                                    enabled = uiState.isFocusedOnSelection,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Маршрут")
                                }
                                OutlinedButton(
                                    onClick = onFocusSelectedWaypoint,
                                    enabled = !uiState.isFocusedOnSelection,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Остановка")
                                }
                            }
                            TextButton(
                                onClick = onOpenSelectedWaypointOnMap,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Показать на главной карте")
                            }
                        }
                        OsmRouteMap(
                            route = null,
                            routeGeometry = uiState.routeGeometry,
                            markers = mapMarkers,
                            focusedMarkerId = focusedMarkerId,
                            onMarkerClick = onOpenWeather
                        )
                    }
                    if (uiState.routeGeometry.isEmpty()) {
                        AppMessageCard(
                            message = "Чтобы отметить остановку, сначала задай точки маршрута.",
                            tone = MessageTone.Info
                        )
                    }
                    uiState.waypoints.forEach { item ->
                        WaypointCard(
                            item = item,
                            isSelected = item.waypoint.id == uiState.selectedWaypointId,
                            onSelect = {
                                onSelectWaypoint(item.waypoint.id)
                            },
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
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onWeather: () -> Unit,
    onDelete: () -> Unit
) {
    val cardColors = if (isSelected) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    } else {
        CardDefaults.cardColors()
    }

    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        colors = cardColors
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
                TextButton(onClick = onSelect, modifier = Modifier.weight(1f)) {
                    Text("Карта")
                }
                TextButton(onClick = onWeather, modifier = Modifier.weight(1f)) {
                    Text("Прогноз")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("Изменить")
                }
                TextButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                    Text("Снять")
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
                routeGeometry = listOf(
                    GeoPoint(61.7865, 34.3469),
                    GeoPoint(61.7921, 34.4022)
                ),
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
                ),
                selectedWaypointId = "wp-1"
            ),
            onBack = {},
            onDeleteWaypoint = {},
            onSelectWaypoint = {},
            onFocusSelectedWaypoint = {},
            onShowRouteOverview = {},
            onOpenSelectedWaypointOnMap = {},
            onEditWaypoint = {},
            onOpenWeather = {},
            onRetry = {}
        )
    }
}
