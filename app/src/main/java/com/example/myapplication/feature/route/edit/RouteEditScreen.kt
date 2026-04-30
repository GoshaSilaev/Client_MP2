package com.example.myapplication.feature.route.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.model.GeoPoint
import com.example.myapplication.model.RouteType
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.EditableRouteMap
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.components.SecondaryActionButton
import com.example.myapplication.ui.components.RetryState
import com.example.myapplication.ui.format.displayLabel
import com.example.myapplication.ui.format.formatDistanceKm
import com.example.myapplication.ui.format.formatGeoPoint
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteEditScreen(
    uiState: RouteEditUiState,
    onBack: () -> Unit,
    onRouteNameChange: (String) -> Unit,
    onRouteTypeChange: (RouteType) -> Unit,
    onNewLatitudeChange: (String) -> Unit,
    onNewLongitudeChange: (String) -> Unit,
    onAddGeometryPoint: () -> Unit,
    onUpdateSelectedGeometryPoint: () -> Unit,
    onAddGeometryPointFromMap: (GeoPoint) -> Unit,
    onUpdateGeometryPointFromMap: (Int, GeoPoint) -> Unit,
    onSelectGeometryPoint: (Int) -> Unit,
    onRemoveGeometryPoint: (Int) -> Unit,
    onMoveGeometryPointUp: (Int) -> Unit,
    onMoveGeometryPointDown: (Int) -> Unit,
    onClearGeometry: () -> Unit,
    onOpenWaypoints: (String) -> Unit,
    onOpenRouteForecast: (String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit
) {
    val showInitializationError = !uiState.isLoading &&
        uiState.routeName.isBlank() &&
        uiState.geometryPoints.isEmpty() &&
        !uiState.errorMessage.isNullOrBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Редактирование маршрута") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            AppEmptyState(
                title = "Маршрут загружается",
                message = "Готовим форму редактирования и карту маршрута.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }
        if (showInitializationError) {
            RetryState(
                title = "Не удалось открыть маршрут",
                message = uiState.errorMessage.orEmpty(),
                actionText = "Повторить",
                onAction = onRetry,
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AppSectionCard(
                title = "Карта редактирования",
                subtitle = uiState.routeType.displayLabel(),
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)
            ) {
                EditableRouteMap(
                    geoPoints = uiState.geometryPoints,
                    selectedIndex = uiState.selectedGeometryPointIndex,
                    onAddPoint = onAddGeometryPointFromMap,
                    onMovePoint = onUpdateGeometryPointFromMap,
                    onSelectPoint = onSelectGeometryPoint
                )
                Text(
                    text = "Тап по карте добавляет новую точку. Перетаскивание маркера меняет координаты. Длина: ${formatDistanceKm(uiState.totalDistanceKm, digits = 2)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AppSectionCard(
                        title = "Основные параметры",
                        subtitle = "Название маршрута и тип прохождения."
                    ) {
                        OutlinedTextField(
                            value = uiState.routeName,
                            onValueChange = onRouteNameChange,
                            label = { Text("Название маршрута") },
                            supportingText = {
                                Text(uiState.routeNameError ?: "Короткое рабочее название для списка и прогноза.")
                            },
                            isError = uiState.routeNameError != null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    Text(
                        text = "Тип маршрута",
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TypeButton(
                            label = "Пеший / автономный",
                            selected = uiState.routeType == RouteType.HIKING,
                            onClick = { onRouteTypeChange(RouteType.HIKING) },
                            modifier = Modifier.weight(1f)
                        )
                        TypeButton(
                            label = "Водный",
                            selected = uiState.routeType == RouteType.WATER,
                            onClick = { onRouteTypeChange(RouteType.WATER) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    AppSectionCard(
                        title = "Добавить или править точку",
                        subtitle = "Координаты WGS84. Широта: -90..90, долгота: -180..180."
                    ) {
                        if (uiState.selectedGeometryPointIndex != null) {
                            Text(
                                text = "Выбрана точка ${uiState.selectedGeometryPointIndex + 1}. Можно двигать маркер на карте или обновить координаты вручную.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = uiState.newPointLatitudeText,
                                onValueChange = onNewLatitudeChange,
                                label = { Text("Широта") },
                                supportingText = {
                                    Text(uiState.newPointLatitudeError ?: "Например, 61.7865")
                                },
                                isError = uiState.newPointLatitudeError != null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = uiState.newPointLongitudeText,
                                onValueChange = onNewLongitudeChange,
                                label = { Text("Долгота") },
                                supportingText = {
                                    Text(uiState.newPointLongitudeError ?: "Например, 34.3469")
                                },
                                isError = uiState.newPointLongitudeError != null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onAddGeometryPoint,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Добавить точку")
                            }
                            OutlinedButton(
                                onClick = onUpdateSelectedGeometryPoint,
                                enabled = uiState.selectedGeometryPointIndex != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Обновить выбранную")
                            }
                        }
                        OutlinedButton(
                            onClick = onClearGeometry,
                            enabled = uiState.geometryPoints.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Очистить геометрию")
                        }
                    }
                }

                if (uiState.geometryPoints.isEmpty()) {
                    item {
                        AppMessageCard(
                            message = "Геометрия еще не задана. Добавь несколько опорных точек, чтобы видеть длину и схему маршрута.",
                            tone = MessageTone.Info
                        )
                    }
                } else {
                    itemsIndexed(
                        items = uiState.geometryPoints,
                        key = { index, _ -> "${uiState.routeId}-gp-$index" }
                    ) { index, point ->
                        GeometryPointCard(
                            index = index,
                            point = point,
                            isSelected = uiState.selectedGeometryPointIndex == index,
                            onSelect = { onSelectGeometryPoint(index) },
                            canMoveUp = index > 0,
                            canMoveDown = index < uiState.geometryPoints.lastIndex,
                            onMoveUp = { onMoveGeometryPointUp(index) },
                            onMoveDown = { onMoveGeometryPointDown(index) },
                            onRemove = { onRemoveGeometryPoint(index) }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SecondaryActionButton(
                            text = "Ключевые точки",
                            onClick = { onOpenWaypoints(uiState.routeId) },
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryActionButton(
                            text = "Прогноз",
                            onClick = { onOpenRouteForecast(uiState.routeId) },
                            modifier = Modifier.weight(1f)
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
                        Text(if (uiState.isSaving) "Сохранение..." else "Сохранить маршрут")
                    }
                }
            }
        }
    }
}

@Composable
private fun GeometryPointCard(
    index: Int,
    point: GeoPoint,
    isSelected: Boolean,
    onSelect: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    AppSectionCard(
        title = if (isSelected) "${index + 1}. Опорная точка · выбрана" else "${index + 1}. Опорная точка",
        subtitle = formatGeoPoint(point, digits = 5)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Используется для расчета длины и размещения ключевых точек.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onSelect,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isSelected) "На карте" else "Выбрать")
            }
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
            TextButton(
                onClick = onRemove,
                modifier = Modifier.weight(1f)
            ) {
                Text("Удалить")
            }
        }
    }
}

@Composable
private fun TypeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) {
            Text(label)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) {
            Text(label)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RouteEditPreview() {
    MyApplicationTheme {
        RouteEditScreen(
            uiState = RouteEditUiState(
                routeId = "route-1",
                isLoading = false,
                routeName = "Карельский трек",
                routeType = RouteType.HIKING,
                geometryPoints = listOf(
                    GeoPoint(61.7865, 34.3469),
                    GeoPoint(61.7921, 34.4022)
                ),
                geometryPointCount = 2,
                totalDistanceKm = 4.13
            ),
            onBack = {},
            onRouteNameChange = {},
            onRouteTypeChange = {},
            onNewLatitudeChange = {},
            onNewLongitudeChange = {},
            onAddGeometryPoint = {},
            onUpdateSelectedGeometryPoint = {},
            onAddGeometryPointFromMap = {},
            onUpdateGeometryPointFromMap = { _, _ -> },
            onSelectGeometryPoint = {},
            onRemoveGeometryPoint = {},
            onMoveGeometryPointUp = {},
            onMoveGeometryPointDown = {},
            onClearGeometry = {},
            onOpenWaypoints = {},
            onOpenRouteForecast = {},
            onSave = {},
            onRetry = {}
        )
    }
}
