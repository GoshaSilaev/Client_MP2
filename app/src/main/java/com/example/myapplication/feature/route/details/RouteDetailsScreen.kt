package com.example.myapplication.feature.route.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.Route
import com.example.myapplication.model.Waypoint
import com.example.myapplication.ui.theme.MyApplicationTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteDetailsScreen(
    uiState: RouteDetailsUiState,
    onBack: () -> Unit,
    onOpenWaypoints: (String) -> Unit,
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
                CenterBlock(
                    text = "Загрузка маршрута...",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is RouteDetailsUiState.Error -> {
                CenterBlock(
                    text = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is RouteDetailsUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp)
                ) {
                    Text(
                        text = uiState.route.routeName,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Дистанция: ${uiState.route.totalDistance.roundToInt()} км · Ключевых точек: ${uiState.waypoints.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "Карта (placeholder) + ключевые точки",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .height(170.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Полилиния отображается символически",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (uiState.waypoints.isEmpty()) {
                                    Text(
                                        text = "Ключевых точек пока нет",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    uiState.waypoints.take(4).forEach { point ->
                                        Text(
                                            text = "${point.orderIndex + 1}. ${point.pointName}: ${point.latitude.format(4)}, ${point.longitude.format(4)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.infoMessage != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .background(
                                    color = Color(0xFFE8F5E9),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.infoMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF1B5E20)
                            )
                        }
                    }

                    Button(
                        onClick = { onOpenWaypoints(uiState.route.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        Text("К ключевым точкам")
                    }

                    OutlinedButton(
                        onClick = onRequestForecast,
                        enabled = !uiState.isMockRequestInProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Text(
                            if (uiState.isMockRequestInProgress) {
                                "Запрос прогноза..."
                            } else {
                                "Запросить прогноз (mock)"
                            }
                        )
                    }

                    TextButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Text("Редактирование маршрута (placeholder)")
                    }

                    Text(
                        text = "Реальная карта/API/агрегация подключаются на следующих этапах.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CenterBlock(
    text: String,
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
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
        if (actionText != null && onAction != null) {
            Button(onClick = onAction, modifier = Modifier.padding(top = 12.dp)) {
                Text(actionText)
            }
        }
    }
}

private fun Double.format(scale: Int): String = "%.${scale}f".format(this)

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
                )
            ),
            onBack = {},
            onOpenWaypoints = {},
            onRequestForecast = {},
            onRetry = {}
        )
    }
}
