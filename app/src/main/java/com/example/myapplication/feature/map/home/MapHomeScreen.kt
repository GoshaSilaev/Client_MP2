package com.example.myapplication.feature.map.home

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.feature.routes.RouteListItem
import com.example.myapplication.feature.routes.WaypointMapMarker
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
import com.example.myapplication.ui.components.rememberOsmRouteMapViewportState
import com.example.myapplication.ui.format.displayLabel
import com.example.myapplication.ui.format.formatDistanceKm

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapHomeScreen(
    uiState: MapHomeUiState,
    onRetry: () -> Unit,
    onCreateRoute: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onDeleteRoute: (String) -> Unit,
    onClearWaypointFocus: () -> Unit,
    onOpenRouteDetails: (String) -> Unit,
    onOpenRouteEdit: (String) -> Unit,
    onOpenWaypointForecast: (String, String) -> Unit,
    onOpenRouteForecast: (String) -> Unit,
    onShowExamples: () -> Unit,
    onCreatedRouteNavigationHandled: () -> Unit
) {
    val routeMapViewportState = rememberOsmRouteMapViewportState()
    val createdRouteId = when (uiState) {
        is MapHomeUiState.Content -> uiState.createdRouteId
        is MapHomeUiState.Empty -> uiState.createdRouteId
        else -> null
    }

    LaunchedEffect(createdRouteId) {
        if (createdRouteId != null) {
            onOpenRouteEdit(createdRouteId)
            onCreatedRouteNavigationHandled()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Карта маршрутов") },
                actions = {
                    TextButton(onClick = onOpenAccount) { Text("Аккаунт") }
                    TextButton(onClick = onOpenOfflineMaps) { Text("Офлайн-карты") }
                    TextButton(onClick = onOpenSettings) { Text("Настройки") }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            MapHomeUiState.Loading -> {
                AppEmptyState(
                    title = "Главный экран загружается",
                    message = "Открываем маршруты и сохраненные прогнозы.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is MapHomeUiState.Error -> {
                RetryState(
                    title = "Не удалось открыть карту",
                    message = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is MapHomeUiState.Empty -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OsmRouteMap(
                        route = null,
                        markers = emptyList(),
                        viewportState = routeMapViewportState,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!uiState.infoMessage.isNullOrBlank()) {
                        AppMessageCard(
                            message = uiState.infoMessage,
                            tone = MessageTone.Success
                        )
                    }
                    Button(
                        onClick = onCreateRoute,
                        enabled = !uiState.isCreatingRoute,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (uiState.isCreatingRoute) "Создание..." else "Создать маршрут")
                    }
                    SecondaryActionButton(
                        text = "Показать примеры",
                        onClick = onShowExamples,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            is MapHomeUiState.Content -> {
                val selected = uiState.routes.firstOrNull { it.route.id == uiState.selectedRouteId }
                    ?: uiState.routes.first()
                val focusedWaypoint = selected.waypoints.firstOrNull { waypoint ->
                    waypoint.id == uiState.focusedWaypointId
                }
                val selectedMarkers = remember(selected.waypoints) {
                    selected.waypoints.map { waypoint ->
                        OsmRouteMarker(
                            id = waypoint.id,
                            latitude = waypoint.latitude,
                            longitude = waypoint.longitude,
                            title = waypoint.title,
                            status = waypoint.status,
                            isForecastOutdated = waypoint.isForecastOutdated
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OsmRouteMap(
                            route = selected.route,
                            markers = selectedMarkers,
                            focusedMarkerId = uiState.focusedWaypointId,
                            onMarkerClick = { waypointId ->
                                onOpenWaypointForecast(selected.route.id, waypointId)
                            },
                            viewportState = routeMapViewportState,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (focusedWaypoint != null) {
                        item {
                            AppMessageCard(
                                message = "Показана остановка: ${focusedWaypoint.title}. Можно вернуться к обзору всего маршрута.",
                                tone = MessageTone.Info
                            )
                        }
                        item {
                            SecondaryActionButton(
                                text = "Показать весь маршрут",
                                onClick = onClearWaypointFocus,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (!uiState.infoMessage.isNullOrBlank()) {
                        item {
                            AppMessageCard(
                                message = uiState.infoMessage,
                                tone = MessageTone.Success
                            )
                        }
                    }

                    if (!selected.forecastEditSummary.isNullOrBlank()) {
                        item {
                            AppMessageCard(
                                message = selected.forecastEditSummary,
                                tone = MessageTone.Warning
                            )
                        }
                    }

                    item {
                        Button(
                            onClick = onCreateRoute,
                            enabled = !uiState.isCreatingRoute,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (uiState.isCreatingRoute) "Создание..." else "Создать маршрут")
                        }
                    }

                    item {
                        QuickActions(
                            routeId = selected.route.id,
                            routeName = selected.route.routeName,
                            onOpenRouteDetails = onOpenRouteDetails,
                            onOpenRouteEdit = onOpenRouteEdit,
                            onOpenRouteForecast = onOpenRouteForecast
                        )
                    }

                    item {
                        Text(
                            text = "Маршруты",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    item {
                        SelectedWaypointSummaryPanel(
                            waypoints = selected.waypoints,
                            onOpenWaypointForecast = { waypointId ->
                                onOpenWaypointForecast(selected.route.id, waypointId)
                            }
                        )
                    }

                    items(
                        items = uiState.routes,
                        key = { item -> item.route.id }
                    ) { item ->
                        RouteCompactCard(
                            item = item,
                            isSelected = item.route.id == selected.route.id,
                            onSelect = { onSelectRoute(item.route.id) },
                            onOpen = { onOpenRouteDetails(item.route.id) },
                            onDelete = { onDeleteRoute(item.route.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedWaypointSummaryPanel(
    waypoints: List<WaypointMapMarker>,
    onOpenWaypointForecast: (String) -> Unit
) {
    AppSectionCard(
        title = "Прогноз по остановкам",
        subtitle = if (waypoints.isEmpty()) {
            "На выбранном маршруте нет остановок"
        } else {
            "Остановок: ${waypoints.size}"
        }
    ) {
        if (waypoints.isEmpty()) {
            MetricBadge("Нет данных")
            return@AppSectionCard
        }

        waypoints.forEach { waypoint ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = waypoint.title,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (waypoint.status != null) {
                        WeatherStatusBadge(status = waypoint.status)
                    } else {
                        MetricBadge("Нет прогноза")
                    }
                }

                Text(
                    text = waypoint.statusExplanation
                        ?: waypoint.forecastMessage
                        ?: "Краткая сводка по остановке пока недоступна.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!waypoint.forecastEditMessage.isNullOrBlank()) {
                    AppMessageCard(
                        message = waypoint.forecastEditMessage,
                        tone = MessageTone.Warning
                    )
                }
                TextButton(
                    onClick = { onOpenWaypointForecast(waypoint.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Открыть прогноз")
                }
            }
        }
    }
}

@Composable
private fun QuickActions(
    routeId: String,
    routeName: String,
    onOpenRouteDetails: (String) -> Unit,
    onOpenRouteEdit: (String) -> Unit,
    onOpenRouteForecast: (String) -> Unit
) {
    AppSectionCard(
        title = "Быстрые действия",
        subtitle = routeName
    ) {
        Button(
            onClick = { onOpenRouteEdit(routeId) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Редактировать маршрут")
        }
        SecondaryActionButton(
            text = "Прогноз",
            onClick = { onOpenRouteForecast(routeId) },
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(
            onClick = { onOpenRouteDetails(routeId) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Открыть карточку маршрута")
        }
    }
}

@Composable
private fun RouteCompactCard(
    item: RouteListItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    AppSectionCard(
        title = item.route.routeName,
        subtitle = "${item.route.routeType.displayLabel()} · ${formatDistanceKm(item.route.totalDistance)} · остановок: ${item.waypointCount}"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricBadge(if (isSelected) "Выбран на карте" else "Доступен")
            if (item.isWeatherStale) {
                MetricBadge("Прогноз устарел")
            }
        }
        if (item.weatherStatus != null) {
            WeatherStatusBadge(status = item.weatherStatus, includePrefix = true)
        } else {
            MetricBadge("Нет прогноза")
        }
        if (!item.weatherSummary.isNullOrBlank()) {
            Text(
                text = "Сводка: ${item.weatherSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!item.forecastEditSummary.isNullOrBlank()) {
            AppMessageCard(
                message = item.forecastEditSummary,
                tone = MessageTone.Warning
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onSelect) {
                Text(if (isSelected) "Выбран" else "Выбрать")
            }
            Text(
                text = if (isSelected) "Основной маршрут для карты" else "Можно быстро переключить на карту",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpen) { Text("Открыть") }
        }
        TextButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Удалить маршрут")
        }
    }
}
