package com.example.myapplication.feature.map.home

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.feature.routes.RouteListItem
import com.example.myapplication.model.Route
import com.example.myapplication.model.RouteType
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.MetricBadge
import com.example.myapplication.ui.components.RouteMapPlaceholderCard
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.SecondaryActionButton
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.displayLabel
import com.example.myapplication.ui.format.formatDistanceKm
import com.example.myapplication.ui.format.formatGeoPoint
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapHomeScreen(
    uiState: MapHomeUiState,
    onRetry: () -> Unit,
    onCreateRoute: () -> Unit,
    onOpenSavedRoutes: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccountStub: () -> Unit,
    onSelectRoute: (String) -> Unit,
    onOpenRouteDetails: (String) -> Unit,
    onOpenRouteEdit: (String) -> Unit,
    onOpenWaypoints: (String) -> Unit,
    onOpenRouteForecast: (String) -> Unit,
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
                    TextButton(onClick = onOpenAccountStub) { Text("Аккаунт") }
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
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RouteMapPlaceholderCard(
                        subtitle = "Маршрутов пока нет",
                        details = "Создай первый маршрут, затем добавь геометрию, точки и локальный прогноз.",
                        geometryPreview = emptyList(),
                        geoPoints = emptyList(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!uiState.infoMessage.isNullOrBlank()) {
                        AppMessageCard(
                            message = uiState.infoMessage,
                            tone = MessageTone.Success
                        )
                    }
                    AppMessageCard(
                        message = "Пользователь: ${uiState.userEmail}. Данные сохраняются локально и доступны после перезапуска.",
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
                        text = "Открыть сохраненные маршруты",
                        onClick = onOpenSavedRoutes,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            is MapHomeUiState.Content -> {
                val selected = uiState.routes.firstOrNull { it.route.id == uiState.selectedRouteId }
                    ?: uiState.routes.first()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    RouteMapPlaceholderCard(
                        subtitle = "Текущий маршрут: ${selected.route.routeName}",
                        details = "${selected.route.routeType.displayLabel()} · ${formatDistanceKm(selected.route.totalDistance, digits = 2)} · точек геометрии: ${selected.route.geometry.size}",
                        geometryPreview = selected.route.geometry.take(4).map(::formatGeoPoint),
                        geoPoints = selected.route.geometry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )

                    AppMessageCard(
                        message = "Пользователь: ${uiState.userEmail}. Экран уже разделяет выбор маршрута, детали и прогноз, так что backend можно подключить без редизайна.",
                        tone = MessageTone.Neutral,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp)
                    )
                    if (!uiState.infoMessage.isNullOrBlank()) {
                        AppMessageCard(
                            message = uiState.infoMessage,
                            tone = MessageTone.Success,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 8.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCreateRoute,
                            enabled = !uiState.isCreatingRoute,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (uiState.isCreatingRoute) "Создание..." else "Создать")
                        }
                        SecondaryActionButton(
                            text = "Сохраненные",
                            onClick = onOpenSavedRoutes,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    QuickActions(
                        routeId = selected.route.id,
                        onOpenRouteDetails = onOpenRouteDetails,
                        onOpenRouteEdit = onOpenRouteEdit,
                        onOpenWaypoints = onOpenWaypoints,
                        onOpenRouteForecast = onOpenRouteForecast
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = uiState.routes,
                            key = { item -> item.route.id }
                        ) { item ->
                            RouteCompactCard(
                                item = item,
                                isSelected = item.route.id == selected.route.id,
                                onSelect = { onSelectRoute(item.route.id) },
                                onOpen = { onOpenRouteDetails(item.route.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActions(
    routeId: String,
    onOpenRouteDetails: (String) -> Unit,
    onOpenRouteEdit: (String) -> Unit,
    onOpenWaypoints: (String) -> Unit,
    onOpenRouteForecast: (String) -> Unit
) {
    AppSectionCard(
        title = "Быстрые действия",
        subtitle = "Редактирование, список точек и прогноз уже разнесены по отдельным сценариям."
    ) {
        Button(
            onClick = { onOpenRouteEdit(routeId) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Редактировать маршрут")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SecondaryActionButton(
                text = "Ключевые точки",
                onClick = { onOpenWaypoints(routeId) },
                modifier = Modifier.weight(1f)
            )
            SecondaryActionButton(
                text = "Прогноз",
                onClick = { onOpenRouteForecast(routeId) },
                modifier = Modifier.weight(1f)
            )
        }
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
    onOpen: () -> Unit
) {
    AppSectionCard(
        title = item.route.routeName,
        subtitle = "${item.route.routeType.displayLabel()} · ${formatDistanceKm(item.route.totalDistance)} · точек: ${item.waypointCount}"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricBadge(if (isSelected) "Выбран на карте" else "Доступен")
            MetricBadge(if (item.isPendingSync) "Ждет sync" else "Синхронизирован")
            MetricBadge("${item.route.geometry.size} гео")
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
        Text(
            text = "Маршрут готов к открытию карточки, редактированию и прогнозу.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
    }
}

@Preview(showBackground = true)
@Composable
private fun MapHomePreview() {
    MyApplicationTheme {
        MapHomeScreen(
            uiState = MapHomeUiState.Content(
                userEmail = "demo@route.app",
                routes = listOf(
                    RouteListItem(
                        route = Route(
                            id = "route-1",
                            userId = "u1",
                            routeName = "Карельский трек",
                            totalDistance = 12.7,
                            routeType = RouteType.HIKING,
                            createdAt = 0L,
                            updatedAt = 0L
                        ),
                        waypointCount = 3,
                        isPendingSync = true,
                        weatherStatus = com.example.myapplication.model.WeatherConditionStatus.ATTENTION,
                        weatherSummary = "Часть точек с устаревшим прогнозом",
                        isWeatherStale = true
                    )
                ),
                selectedRouteId = "route-1"
            ),
            onRetry = {},
            onCreateRoute = {},
            onOpenSavedRoutes = {},
            onOpenSettings = {},
            onOpenAccountStub = {},
            onSelectRoute = {},
            onOpenRouteDetails = {},
            onOpenRouteEdit = {},
            onOpenWaypoints = {},
            onOpenRouteForecast = {},
            onCreatedRouteNavigationHandled = {}
        )
    }
}
