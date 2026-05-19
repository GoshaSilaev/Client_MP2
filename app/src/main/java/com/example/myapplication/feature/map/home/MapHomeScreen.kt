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
import com.example.myapplication.model.RouteType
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
                    TextButton(onClick = onOpenOfflineMaps) { Text("Офлайн") }
                    TextButton(onClick = onOpenSettings) { Text("Настройки") }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            MapHomeUiState.Loading -> {
                AppEmptyState(
                    title = "Главный экран загружается",
                    message = "Поднимаем локальную сессию, маршруты и сохраненные прогнозы.",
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!uiState.infoMessage.isNullOrBlank()) {
                        AppMessageCard(
                            message = uiState.infoMessage,
                            tone = MessageTone.Success
                        )
                    }
                    AppMessageCard(
                        message = "Аккаунт: ${uiState.userEmail}. Данные сохраняются на устройстве.",
                        tone = MessageTone.Neutral
                    )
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
                            status = waypoint.status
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

                    item {
                        AppMessageCard(
                            message = "Аккаунт: ${uiState.userEmail}",
                            tone = MessageTone.Neutral
                        )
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
                        SelectedWaypointSummaryPanelFixed(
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
private fun SelectedWaypointSummaryPanelFixed(
    waypoints: List<WaypointMapMarker>,
    onOpenWaypointForecast: (String) -> Unit
) {
    AppSectionCard(
        title = "\u041f\u0440\u043e\u0433\u043d\u043e\u0437 \u043f\u043e \u043e\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430\u043c",
        subtitle = if (waypoints.isEmpty()) {
            "\u041d\u0430 \u0432\u044b\u0431\u0440\u0430\u043d\u043d\u043e\u043c \u043c\u0430\u0440\u0448\u0440\u0443\u0442\u0435 \u043d\u0435\u0442 \u043e\u0441\u0442\u0430\u043d\u043e\u0432\u043e\u043a"
        } else {
            "\u041e\u0441\u0442\u0430\u043d\u043e\u0432\u043e\u043a: ${waypoints.size}"
        }
    ) {
        if (waypoints.isEmpty()) {
            MetricBadge("\u041d\u0435\u0442 \u0434\u0430\u043d\u043d\u044b\u0445")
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
                        MetricBadge("\u041d\u0435\u0442 \u043f\u0440\u043e\u0433\u043d\u043e\u0437\u0430")
                    }
                }

                Text(
                    text = waypoint.statusExplanation
                        ?: waypoint.forecastMessage
                        ?: "\u041a\u0440\u0430\u0442\u043a\u0430\u044f \u0441\u0432\u043e\u0434\u043a\u0430 \u043f\u043e \u043e\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0435 \u043f\u043e\u043a\u0430 \u043d\u0435\u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { onOpenWaypointForecast(waypoint.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("\u041e\u0442\u043a\u0440\u044b\u0442\u044c \u043f\u0440\u043e\u0433\u043d\u043e\u0437")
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
        title = "РџСЂРѕРіРЅРѕР· РїРѕ РѕСЃС‚Р°РЅРѕРІРєР°Рј",
        subtitle = if (waypoints.isEmpty()) {
            "РќР° РІС‹Р±СЂР°РЅРЅРѕРј РјР°СЂС€СЂСѓС‚Рµ РЅРµС‚ РѕСЃС‚Р°РЅРѕРІРѕРє"
        } else {
            "РћСЃС‚Р°РЅРѕРІРѕРє: ${waypoints.size}"
        }
    ) {
        if (waypoints.isEmpty()) {
            MetricBadge("РќРµС‚ РґР°РЅРЅС‹С…")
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
                        MetricBadge("РќРµС‚ РїСЂРѕРіРЅРѕР·Р°")
                    }
                }

                Text(
                    text = waypoint.statusExplanation
                        ?: waypoint.forecastMessage
                        ?: "РљСЂР°С‚РєР°СЏ СЃРІРѕРґРєР° РїРѕ РѕСЃС‚Р°РЅРѕРІРєРµ РїРѕРєР° РЅРµРґРѕСЃС‚СѓРїРЅР°.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { onOpenWaypointForecast(waypoint.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("РћС‚РєСЂС‹С‚СЊ РїСЂРѕРіРЅРѕР·")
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
            MetricBadge(if (item.isPendingSync) "Ждет синхронизации" else "Синхронизирован")
            MetricBadge("Точек: ${item.route.geometry.size}")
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
