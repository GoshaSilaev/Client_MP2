package com.example.myapplication.feature.routes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.Route
import com.example.myapplication.model.WeatherConditionStatus
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MetricBadge
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.components.WeatherStatusBadge
import com.example.myapplication.ui.format.displayLabel
import com.example.myapplication.ui.format.formatDistanceKm
import com.example.myapplication.ui.format.formatTimestamp
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutesListScreen(
    uiState: RoutesUiState,
    screenTitle: String = "Сохраненные маршруты",
    onCreateRoute: () -> Unit,
    onDeleteRoute: (String) -> Unit,
    onOpenRoute: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onShowExamples: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(screenTitle) },
                navigationIcon = {
                    if (onBack != null) {
                        TextButton(onClick = onBack) { Text("Назад") }
                    }
                },
                actions = {
                    TextButton(onClick = onOpenSettings) {
                        Text("Настройки")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            RoutesUiState.Loading -> {
                AppEmptyState(
                    title = "Маршруты загружаются",
                    message = "Открываем сохраненные маршруты и остановки.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            RoutesUiState.Empty -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Маршрутов пока нет",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Создай первый маршрут или загрузи учебные примеры.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Button(
                        onClick = onCreateRoute,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp)
                    ) {
                        Text("Создать маршрут")
                    }
                    TextButton(
                        onClick = onShowExamples,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Показать примеры")
                    }
                }
            }

            is RoutesUiState.Error -> {
                RetryState(
                    title = "Не удалось открыть маршруты",
                    message = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is RoutesUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Button(
                        onClick = onCreateRoute,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, top = 12.dp, end = 16.dp)
                    ) {
                        Text("Создать маршрут")
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 16.dp,
                            vertical = 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = uiState.routes,
                            key = { routeItem -> routeItem.route.id }
                        ) { routeItem ->
                            RouteCard(
                                route = routeItem.route,
                                waypointCount = routeItem.waypointCount,
                                isPendingSync = routeItem.isPendingSync,
                                weatherStatus = routeItem.weatherStatus,
                                weatherSummary = routeItem.weatherSummary,
                                isWeatherStale = routeItem.isWeatherStale,
                                onOpen = { onOpenRoute(routeItem.route.id) },
                                onDelete = { onDeleteRoute(routeItem.route.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteCard(
    route: Route,
    waypointCount: Int,
    isPendingSync: Boolean,
    weatherStatus: WeatherConditionStatus?,
    weatherSummary: String?,
    isWeatherStale: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    AppSectionCard(
        title = route.routeName,
        subtitle = "Обновлено ${formatTimestamp(route.updatedAt)}"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricBadge(route.routeType.displayLabel())
            MetricBadge("$waypointCount остановок")
            MetricBadge(if (isPendingSync) "Ждет синхронизации" else "Синхронизирован")
            if (isWeatherStale) {
                MetricBadge("Прогноз устарел")
            }
        }
        if (weatherStatus != null) {
            WeatherStatusBadge(status = weatherStatus, includePrefix = true)
        } else {
            MetricBadge("Нет прогноза")
        }
        Text(
            text = "Дистанция: ${formatDistanceKm(route.totalDistance)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Точек маршрута: ${route.geometry.size}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!weatherSummary.isNullOrBlank()) {
            Text(
                text = "Сводка: $weatherSummary",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "Маршрут можно открыть, редактировать и использовать без сети.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onOpen) { Text("Открыть") }
            TextButton(onClick = onDelete) { Text("Удалить") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RoutesListScreenContentPreview() {
    MyApplicationTheme {
        RoutesListScreen(
            uiState = RoutesUiState.Content(
                routes = listOf(
                    RouteListItem(
                        route = Route(
                            id = "route-1",
                            userId = "user-1",
                            routeName = "Демо маршрут",
                            totalDistance = 14.2,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        ),
                        waypointCount = 3,
                        isPendingSync = true,
                        weatherStatus = WeatherConditionStatus.ATTENTION,
                        weatherSummary = "Часть остановок с устаревшим прогнозом",
                        isWeatherStale = true
                    )
                )
            ),
            onCreateRoute = {},
            onDeleteRoute = {},
            onOpenRoute = {},
            onRetry = {},
            onBack = null,
            onOpenSettings = {},
            onShowExamples = {}
        )
    }
}
