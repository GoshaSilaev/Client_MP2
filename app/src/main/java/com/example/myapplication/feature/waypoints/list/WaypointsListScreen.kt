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
import androidx.compose.material3.Card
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
import com.example.myapplication.model.Waypoint
import com.example.myapplication.ui.theme.MyApplicationTheme
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaypointsListScreen(
    uiState: WaypointsListUiState,
    onBack: () -> Unit,
    onAddWaypoint: () -> Unit,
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
                        else -> "Ключевые точки"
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
                CenterState(
                    text = "Загрузка точек...",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WaypointsListUiState.Error -> {
                CenterState(
                    text = uiState.message,
                    actionText = "Повторить",
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WaypointsListUiState.Empty -> {
                CenterState(
                    text = "Точек пока нет",
                    actionText = "Добавить точку",
                    onAction = onAddWaypoint,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is WaypointsListUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Button(
                        onClick = onAddWaypoint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, top = 12.dp, end = 16.dp)
                    ) {
                        Text("Добавить точку")
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = uiState.waypoints,
                            key = { waypoint -> waypoint.id }
                        ) { waypoint ->
                            WaypointCard(
                                waypoint = waypoint,
                                onEdit = { onEditWaypoint(waypoint.id) },
                                onWeather = { onOpenWeather(waypoint.id) },
                                onDelete = { onDeleteWaypoint(waypoint.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaypointCard(
    waypoint: Waypoint,
    onEdit: () -> Unit,
    onWeather: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "${waypoint.orderIndex + 1}. ${waypoint.pointName}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Координаты: ${waypoint.latitude.format(4)}, ${waypoint.longitude.format(4)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = "ETA: ${formatTime(waypoint.estimatedArrivalTime)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) { Text("Редактировать") }
                TextButton(onClick = onWeather) { Text("Погода") }
                TextButton(onClick = onDelete) { Text("Удалить") }
            }
        }
    }
}

@Composable
private fun CenterState(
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

private fun formatTime(timestamp: Long?): String {
    if (timestamp == null) return "не задано"
    return DateFormat.getDateTimeInstance(
        DateFormat.SHORT,
        DateFormat.SHORT
    ).format(Date(timestamp))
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
                    Waypoint(
                        id = "wp-1",
                        routeId = "route-1",
                        latitude = 61.7865,
                        longitude = 34.3469,
                        pointName = "Старт",
                        estimatedArrivalTime = System.currentTimeMillis(),
                        orderIndex = 0
                    )
                )
            ),
            onBack = {},
            onAddWaypoint = {},
            onDeleteWaypoint = {},
            onEditWaypoint = {},
            onOpenWeather = {},
            onRetry = {}
        )
    }
}
