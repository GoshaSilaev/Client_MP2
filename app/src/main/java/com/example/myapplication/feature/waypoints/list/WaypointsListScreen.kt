package com.example.myapplication.feature.waypoints.list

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
import com.example.myapplication.ui.components.OsmRoutePreviewMap
import com.example.myapplication.ui.components.RouteSketchMarker
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.formatGeoPoint
import com.example.myapplication.ui.format.formatTimestampOrDash
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaypointsListScreen(
    uiState: WaypointsListUiState,
    onBack: () -> Unit,
    onAddWaypoint: () -> Unit,
    onDeleteWaypoint: (String) -> Unit,
    onSelectWaypoint: (String) -> Unit,
    onFocusSelectedWaypoint: () -> Unit,
    onShowRouteOverview: () -> Unit,
    onOpenSelectedWaypointOnMap: () -> Unit,
    onMoveWaypointUp: (String) -> Unit,
    onMoveWaypointDown: (String) -> Unit,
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
                        else -> "Остановки"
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
                    title = "Остановки загружаются",
                    message = "Открываем места прогноза на маршруте.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WaypointsListUiState.Error -> {
                RetryState(
                    title = "Не удалось открыть остановки",
                    message = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WaypointsListUiState.Empty -> {
                val canAddStop = uiState.routeGeometry.isNotEmpty()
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
                            text = if (canAddStop) {
                                "Линия готова. Теперь добавь остановки для времени прохождения и прогноза."
                            } else {
                                "Сначала задай линию маршрута в редакторе, затем добавь остановки."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OsmRoutePreviewMap(
                            geoPoints = uiState.routeGeometry,
                            markers = emptyList()
                        )
                    }
                    AppEmptyState(
                        title = "Остановок пока нет",
                        message = "Остановка — место на линии маршрута, для которого задается время и строится прогноз.",
                        actionText = if (canAddStop) "Добавить остановку" else null,
                        onAction = if (canAddStop) onAddWaypoint else null,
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
                        RouteSketchMarker(
                            point = GeoPoint(
                                item.waypoint.latitude,
                                item.waypoint.longitude
                            ),
                            status = item.quickStatus,
                            isSelected = item.waypoint.id == uiState.selectedWaypointId
                        )
                    }
                }
                val focusedPoint = remember(selectedWaypoint, uiState.isFocusedOnSelection) {
                    selectedWaypoint
                        ?.takeIf { uiState.isFocusedOnSelection }
                        ?.let { waypoint -> GeoPoint(waypoint.latitude, waypoint.longitude) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        AppSectionCard(
                            title = "Линия и остановки",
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
                                } ?: "Выбери остановку, чтобы проверить место и прогноз.",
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
                                        Text("К остановке")
                                    }
                                }
                                TextButton(
                                    onClick = onOpenSelectedWaypointOnMap,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Показать на главной карте")
                                }
                            }
                            OsmRoutePreviewMap(
                                geoPoints = uiState.routeGeometry,
                                markers = mapMarkers,
                                focusedPoint = focusedPoint
                            )
                        }
                    }
                    item {
                        Button(
                            onClick = onAddWaypoint,
                            enabled = uiState.routeGeometry.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Добавить остановку")
                        }
                    }
                    if (uiState.routeGeometry.isEmpty()) {
                        item {
                            AppMessageCard(
                                message = "Чтобы добавить остановку, сначала задай линию маршрута.",
                                tone = MessageTone.Info
                            )
                        }
                    }
                    items(
                        items = uiState.waypoints,
                        key = { item -> item.waypoint.id }
                    ) { item ->
                        WaypointCard(
                            item = item,
                            isSelected = item.waypoint.id == uiState.selectedWaypointId,
                            canMoveUp = item.waypoint.orderIndex > 0,
                            canMoveDown = item.waypoint.orderIndex < uiState.waypoints.lastIndex,
                            onSelect = {
                                onSelectWaypoint(item.waypoint.id)
                            },
                            onMoveUp = { onMoveWaypointUp(item.waypoint.id) },
                            onMoveDown = { onMoveWaypointDown(item.waypoint.id) },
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
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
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
                text = "Время прохождения: ${formatTimestampOrDash(item.waypoint.estimatedArrivalTime)}",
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Выше")
                }
                OutlinedButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Ниже")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onSelect) { Text(if (isSelected) "На карте" else "Показать") }
                TextButton(onClick = onEdit) { Text("Редактировать") }
                TextButton(onClick = onWeather) { Text("Прогноз") }
                TextButton(onClick = onDelete) { Text("Удалить") }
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
            onAddWaypoint = {},
            onDeleteWaypoint = {},
            onSelectWaypoint = {},
            onFocusSelectedWaypoint = {},
            onShowRouteOverview = {},
            onOpenSelectedWaypointOnMap = {},
            onMoveWaypointUp = {},
            onMoveWaypointDown = {},
            onEditWaypoint = {},
            onOpenWeather = {},
            onRetry = {}
        )
    }
}
