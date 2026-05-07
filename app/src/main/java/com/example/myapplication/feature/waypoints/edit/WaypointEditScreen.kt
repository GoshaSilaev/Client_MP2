package com.example.myapplication.feature.waypoints.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.OsmRouteMap
import com.example.myapplication.ui.components.OsmRouteMarker
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaypointEditScreen(
    uiState: WaypointEditUiState,
    onBack: () -> Unit,
    onPointNameChange: (String) -> Unit,
    onEstimatedArrivalChange: (String) -> Unit,
    onSave: () -> Unit,
    onSaved: () -> Unit,
    onRetry: () -> Unit
) {
    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onSaved()
    }

    val showInitializationError = !uiState.isLoading &&
        !uiState.isCreateMode &&
        uiState.pointName.isBlank() &&
        uiState.latitudeText.isBlank() &&
        uiState.longitudeText.isBlank() &&
        !uiState.errorMessage.isNullOrBlank()
    val currentPoint = remember(uiState.latitudeText, uiState.longitudeText) {
        uiState.latitudeText.toDoubleOrNull()?.let { latitude ->
            uiState.longitudeText.toDoubleOrNull()?.let { longitude ->
                GeoPoint(latitude, longitude)
            }
        }
    }
    val mapMarkers = remember(currentPoint, uiState.pointName) {
        currentPoint?.let { point ->
            listOf(
                OsmRouteMarker(
                    id = STOP_MARKER_ID,
                    latitude = point.latitude,
                    longitude = point.longitude,
                    title = uiState.pointName.ifBlank { "Остановка" },
                    status = null
                )
            )
        }.orEmpty()
    }
    val canSave = !uiState.isSaving &&
        (!uiState.isCreateMode || uiState.routeGeometry.isNotEmpty())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.screenTitle) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            AppEmptyState(
                title = "Остановка загружается",
                message = "Открываем место, время прохождения и порядок на маршруте.",
                modifier = Modifier
                    .padding(innerPadding)
            )
        } else if (showInitializationError) {
            RetryState(
                title = "Не удалось открыть остановку",
                message = uiState.errorMessage.orEmpty(),
                actionText = "Повторить",
                onAction = onRetry,
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AppSectionCard(
                        title = "Место остановки",
                        subtitle = "Порядок на маршруте: ${uiState.orderIndex + 1}"
                    ) {
                        OsmRouteMap(
                            route = null,
                            routeGeometry = uiState.routeGeometry,
                            markers = mapMarkers,
                            focusedMarkerId = currentPoint?.let { STOP_MARKER_ID },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (uiState.routeGeometry.isNotEmpty()) {
                                "Место задается точкой маршрута. Изменить его можно в редакторе маршрута."
                            } else {
                                "Сначала задай точки маршрута, потом отметь остановку."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = uiState.pointName,
                        onValueChange = onPointNameChange,
                        label = { Text("Название остановки") },
                        supportingText = {
                            Text(uiState.pointNameError ?: "Короткое имя для списка и прогноза.")
                        },
                        isError = uiState.pointNameError != null,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = uiState.estimatedArrivalText,
                        onValueChange = onEstimatedArrivalChange,
                        label = { Text("Дата и время прохождения") },
                        supportingText = {
                            Text(
                                uiState.estimatedArrivalError ?: buildEtaSupportingText(
                                    formatHint = uiState.etaFormatHint,
                                    forecastHint = uiState.etaForecastHint
                                )
                            )
                        },
                        isError = uiState.estimatedArrivalError != null,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        singleLine = true
                    )
                }

                if (!uiState.infoMessage.isNullOrBlank()) {
                    item {
                        AppMessageCard(
                            message = uiState.infoMessage,
                            tone = MessageTone.Success
                        )
                    }
                }
                if (!uiState.errorMessage.isNullOrBlank()) {
                    item {
                        AppMessageCard(
                            message = uiState.errorMessage,
                            tone = MessageTone.Error
                        )
                    }
                }

                item {
                    Button(
                        onClick = onSave,
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (uiState.isSaving) {
                                "Сохранение..."
                            } else if (uiState.isCreateMode) {
                                "Сохранить остановку"
                            } else {
                                "Сохранить изменения"
                            }
                        )
                    }
                }
            }
        }
    }
}

private const val STOP_MARKER_ID = "selected-stop"

private fun buildEtaSupportingText(
    formatHint: String,
    forecastHint: String?
): String {
    return listOfNotNull(formatHint, forecastHint)
        .filter { item -> item.isNotBlank() }
        .joinToString("\n")
}

@Preview(showBackground = true)
@Composable
private fun WaypointEditPreview() {
    MyApplicationTheme {
        WaypointEditScreen(
            uiState = WaypointEditUiState(
                isCreateMode = true,
                isLoading = false,
                screenTitle = "Создание остановки",
                orderIndex = 2,
                pointName = "Смотровая площадка",
                estimatedArrivalText = "10.04.2026 18:30",
                latitudeText = "61.7921",
                longitudeText = "34.4022",
                routeGeometry = listOf(
                    GeoPoint(61.7865, 34.3469),
                    GeoPoint(61.7921, 34.4022),
                    GeoPoint(61.8110, 34.4558)
                )
            ),
            onBack = {},
            onPointNameChange = {},
            onEstimatedArrivalChange = {},
            onSave = {},
            onSaved = {},
            onRetry = {}
        )
    }
}
