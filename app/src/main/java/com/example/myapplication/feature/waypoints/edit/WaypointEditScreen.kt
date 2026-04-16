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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.WaypointPickerMap
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaypointEditScreen(
    uiState: WaypointEditUiState,
    onBack: () -> Unit,
    onPointNameChange: (String) -> Unit,
    onEstimatedArrivalChange: (String) -> Unit,
    onLatitudeChange: (String) -> Unit,
    onLongitudeChange: (String) -> Unit,
    onPickPointFromMap: (GeoPoint) -> Unit,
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
                title = "Форма точки загружается",
                message = "Подтягиваем локальные координаты, ETA и порядок в маршруте.",
                modifier = Modifier
                    .padding(innerPadding)
            )
        } else if (showInitializationError) {
            RetryState(
                title = "Не удалось открыть точку",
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
                        title = "Карта точки",
                        subtitle = "Порядок в маршруте: ${uiState.orderIndex + 1}"
                    ) {
                        WaypointPickerMap(
                            point = uiState.latitudeText.toDoubleOrNull()?.let { latitude ->
                                uiState.longitudeText.toDoubleOrNull()?.let { longitude ->
                                    GeoPoint(latitude, longitude)
                                }
                            },
                            routeGeometry = uiState.routeGeometry,
                            referencePoints = uiState.referencePoints,
                            onPickPoint = onPickPointFromMap
                        )
                        Text(
                            text = if (uiState.routeGeometry.isNotEmpty() || uiState.referencePoints.isNotEmpty()) {
                                "Линия маршрута и серые маркеры помогают поставить waypoint в контекст пути. Тап ставит точку, маркер можно перетаскивать."
                            } else {
                                "Тап по карте ставит точку. Маркер можно перетаскивать для точной коррекции координат."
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
                        label = { Text("Название точки") },
                        supportingText = {
                            Text(uiState.pointNameError ?: "Короткое имя для списка точек и прогноза.")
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
                item {
                    OutlinedTextField(
                        value = uiState.latitudeText,
                        onValueChange = onLatitudeChange,
                        label = { Text("Широта") },
                        supportingText = {
                            Text(uiState.latitudeError ?: "Диапазон: -90..90")
                        },
                        isError = uiState.latitudeError != null,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = uiState.longitudeText,
                        onValueChange = onLongitudeChange,
                        label = { Text("Долгота") },
                        supportingText = {
                            Text(uiState.longitudeError ?: "Диапазон: -180..180")
                        },
                        isError = uiState.longitudeError != null,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                        enabled = !uiState.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (uiState.isSaving) {
                                "Сохранение..."
                            } else if (uiState.isCreateMode) {
                                "Создать точку"
                            } else {
                                "Сохранить изменения"
                            }
                        )
                    }
                }
                item {
                    Text(
                        text = "Форма уже готова к backend-интеграции: `routeId` и `waypointId` приходят из навигации, а поля ETA/координат нормализуются до сохранения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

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
                screenTitle = "Создание точки",
                orderIndex = 2,
                pointName = "Смотровая площадка",
                estimatedArrivalText = "10.04.2026 18:30",
                latitudeText = "61.7921",
                longitudeText = "34.4022",
                routeGeometry = listOf(
                    GeoPoint(61.7865, 34.3469),
                    GeoPoint(61.7921, 34.4022),
                    GeoPoint(61.8110, 34.4558)
                ),
                referencePoints = listOf(
                    GeoPoint(61.7865, 34.3469),
                    GeoPoint(61.8110, 34.4558)
                )
            ),
            onBack = {},
            onPointNameChange = {},
            onEstimatedArrivalChange = {},
            onLatitudeChange = {},
            onLongitudeChange = {},
            onPickPointFromMap = {},
            onSave = {},
            onSaved = {},
            onRetry = {}
        )
    }
}
