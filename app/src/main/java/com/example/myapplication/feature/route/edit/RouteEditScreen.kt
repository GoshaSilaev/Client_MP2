package com.example.myapplication.feature.route.edit

import android.view.ContextThemeWrapper
import android.widget.TimePicker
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
    onStopPointToggle: (Int, Boolean) -> Unit,
    onStopPointNameChange: (Int, String) -> Unit,
    onStopArrivalTimeSelected: (Int, Long) -> Unit,
    onStopDurationHoursChange: (Int, String) -> Unit,
    onClearGeometry: () -> Unit,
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
                title = { Text("Маршрут") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            AppEmptyState(
                title = "Маршрут загружается",
                message = "Открываем карту и данные маршрута.",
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

        val selectedGeometryPointIndex = uiState.selectedGeometryPointIndex
            ?.takeIf { index -> index in uiState.geometryPoints.indices }
        val geometryPointKeys = remember(uiState.routeId, uiState.geometryPoints) {
            uiState.geometryPoints.stableRoutePointKeys(uiState.routeId)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AppSectionCard(
                    title = "Точки маршрута",
                    subtitle = uiState.routeType.displayLabel()
                ) {
                    EditableRouteMap(
                        geoPoints = uiState.geometryPoints,
                        selectedIndex = selectedGeometryPointIndex,
                        stopIndexes = uiState.stopPointIndexes,
                        onAddPoint = onAddGeometryPointFromMap,
                        onMovePoint = onUpdateGeometryPointFromMap,
                        onSelectPoint = onSelectGeometryPoint
                    )
                    Text(
                        text = "Тап добавляет точку маршрута. Длина: ${formatDistanceKm(uiState.totalDistanceKm)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

                item {
                    AppSectionCard(
                        title = "Основные параметры",
                        subtitle = "Название и тип маршрута."
                    ) {
                        OutlinedTextField(
                            value = uiState.routeName,
                            onValueChange = onRouteNameChange,
                            label = { Text("Название маршрута") },
                            supportingText = {
                                    Text(uiState.routeNameError ?: "Короткое название для списка.")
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
                            label = "Пеший",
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
                        title = "Точка маршрута",
                        subtitle = "Добавь точку и отметь галочкой, если это остановка."
                    ) {
                        if (selectedGeometryPointIndex != null) {
                            Text(
                                text = "Выбрана точка ${selectedGeometryPointIndex + 1}. Можно двигать маркер на карте или обновить координаты вручную.",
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
                                enabled = selectedGeometryPointIndex != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Обновить")
                            }
                        }
                        OutlinedButton(
                            onClick = onClearGeometry,
                            enabled = uiState.geometryPoints.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Очистить линию")
                        }
                    }
                }

                if (uiState.geometryPoints.isEmpty()) {
                    item {
                        AppMessageCard(
                            message = "Маршрут еще не задан. Добавь точки на карте.",
                            tone = MessageTone.Info
                        )
                    }
                } else {
                    itemsIndexed(
                        items = uiState.geometryPoints,
                        key = { index, point ->
                            geometryPointKeys.getOrElse(index) {
                                routePointKey(uiState.routeId, point, index)
                            }
                        }
                    ) { index, point ->
                        GeometryPointCard(
                            index = index,
                            point = point,
                            isStop = index in uiState.stopPointIndexes,
                            pointName = uiState.stopPointNames[index].orEmpty(),
                            arrivalTime = uiState.stopArrivalTimes[index],
                            arrivalTimeError = uiState.stopArrivalTimeErrors[index],
                            durationHoursText = uiState.stopDurationHourTexts[index].orEmpty(),
                            durationHoursError = uiState.stopDurationHourErrors[index],
                            isSelected = selectedGeometryPointIndex == index,
                            onSelect = { onSelectGeometryPoint(index) },
                            onStopChange = { checked -> onStopPointToggle(index, checked) },
                            onStopPointNameChange = { value -> onStopPointNameChange(index, value) },
                            onArrivalTimeSelected = { value -> onStopArrivalTimeSelected(index, value) },
                            onDurationHoursChange = { value -> onStopDurationHoursChange(index, value) },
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
                            text = "Прогноз",
                            onClick = { onOpenRouteForecast(uiState.routeId) },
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

@Composable
private fun GeometryPointCard(
    index: Int,
    point: GeoPoint,
    isStop: Boolean,
    pointName: String,
    arrivalTime: Long?,
    arrivalTimeError: String?,
    durationHoursText: String,
    durationHoursError: String?,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onStopChange: (Boolean) -> Unit,
    onStopPointNameChange: (String) -> Unit,
    onArrivalTimeSelected: (Long) -> Unit,
    onDurationHoursChange: (String) -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    var showArrivalDialog by remember { mutableStateOf(false) }
    var showArrivalTimeDialog by remember { mutableStateOf(false) }
    var selectedDateMillis by remember { mutableStateOf<Long?>(null) }
    var showDurationDialog by remember { mutableStateOf(false) }

    AppSectionCard(
        title = if (isSelected) "${index + 1}. Точка маршрута · выбрана" else "${index + 1}. Точка маршрута",
        subtitle = formatGeoPoint(point, digits = 5)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Задает линию маршрута.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isStop,
                onCheckedChange = onStopChange
            )
            Text(
                text = "Остановка для прогноза",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (isStop) {
            OutlinedTextField(
                value = pointName,
                onValueChange = onStopPointNameChange,
                label = { Text("Название ключевой точки") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        selectedDateMillis = startOfDayUtcMillis(arrivalTime ?: System.currentTimeMillis())
                        showArrivalDialog = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(formatArrivalButtonText(arrivalTime))
                }
                OutlinedButton(
                    onClick = { showDurationDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(formatDurationButtonText(durationHoursText))
                }
            }
            val stopTimeError = arrivalTimeError ?: durationHoursError
            if (stopTimeError != null) {
                Text(
                    text = stopTimeError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onSelect,
                modifier = Modifier.weight(1f)
            ) {
                Text("Выбрать")
            }
            OutlinedButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.weight(1f)
            ) {
                Text("Вверх")
            }
            OutlinedButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.weight(1f)
            ) {
                Text("Вниз")
            }
        }
        TextButton(
            onClick = onRemove,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Удалить точку")
        }
    }

    if (showArrivalDialog) {
        StopArrivalDateDialog(
            initialTime = arrivalTime,
            onDismiss = { showArrivalDialog = false },
            onConfirm = { dateMillis ->
                selectedDateMillis = dateMillis
                showArrivalDialog = false
                showArrivalTimeDialog = true
            }
        )
    }

    if (showArrivalTimeDialog) {
        StopArrivalTimeDialog(
            initialTime = arrivalTime,
            selectedDateMillis = selectedDateMillis ?: startOfDayUtcMillis(System.currentTimeMillis()),
            onBack = {
                showArrivalTimeDialog = false
                showArrivalDialog = true
            },
            onDismiss = { showArrivalTimeDialog = false },
            onConfirm = { hour, minute ->
                onArrivalTimeSelected(
                    combineDateAndTime(
                        dateUtcMillis = selectedDateMillis ?: startOfDayUtcMillis(System.currentTimeMillis()),
                        hour = hour,
                        minute = minute
                    )
                )
                showArrivalTimeDialog = false
            }
        )
    }

    if (showDurationDialog) {
        StopDurationDialog(
            initialHoursText = durationHoursText,
            onDismiss = { showDurationDialog = false },
            onConfirm = { value ->
                onDurationHoursChange(value)
                showDurationDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StopArrivalDateDialog(
    initialTime: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val initialCalendar = remember(initialTime) {
        Calendar.getInstance().apply {
            timeInMillis = initialTime ?: System.currentTimeMillis()
        }
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = startOfDayUtcMillis(initialCalendar.timeInMillis)
    )
    val density = LocalDensity.current
    val compactDatePickerDensity = remember(density) {
        Density(
            density = density.density * COMPACT_DATE_PICKER_SCALE,
            fontScale = density.fontScale
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val dateMillis = datePickerState.selectedDateMillis
                    if (dateMillis == null) {
                        errorText = "Выбери дату"
                    } else {
                        onConfirm(dateMillis)
                    }
                }
            ) {
                Text("Далее")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Дата прохождения",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp)
            )
            CompositionLocalProvider(LocalDensity provides compactDatePickerDensity) {
                DatePicker(
                    state = datePickerState,
                    title = null,
                    headline = null,
                    showModeToggle = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            errorText?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
                )
            }
        }
    }
}

private const val COMPACT_DATE_PICKER_SCALE = 0.72f

@Composable
private fun StopArrivalTimeDialog(
    initialTime: Long?,
    selectedDateMillis: Long,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val initialCalendar = remember(initialTime) {
        Calendar.getInstance().apply {
            timeInMillis = initialTime ?: System.currentTimeMillis()
        }
    }
    var selectedHour by remember(initialTime) {
        mutableIntStateOf(initialCalendar.get(Calendar.HOUR_OF_DAY))
    }
    var selectedMinute by remember(initialTime) {
        mutableIntStateOf(initialCalendar.get(Calendar.MINUTE))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Время прохождения") },
        text = {
            Column {
                Text(
                    text = formatShortStopTimestamp(
                        combineDateAndTime(selectedDateMillis, selectedHour, selectedMinute)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                AndroidView(
                    factory = { context ->
                        TimePicker(
                            ContextThemeWrapper(
                                context,
                                R.style.WidgetMyApplicationSpinnerTimePicker
                            )
                        ).apply {
                            setIs24HourView(true)
                            hour = selectedHour
                            minute = selectedMinute
                            setOnTimeChangedListener { _, hourOfDay, selected ->
                                selectedHour = hourOfDay
                                selectedMinute = selected
                            }
                        }
                    },
                    update = { picker ->
                        if (picker.hour != selectedHour) picker.hour = selectedHour
                        if (picker.minute != selectedMinute) picker.minute = selectedMinute
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedHour, selectedMinute) }) {
                Text("Готово")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onBack) {
                    Text("Дата")
                }
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }
            }
        }
    )
}

@Composable
private fun StopDurationDialog(
    initialHoursText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var durationText by remember(initialHoursText) { mutableStateOf(initialHoursText) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Длительность стоянки") },
        text = {
            Column {
                OutlinedTextField(
                    value = durationText,
                    onValueChange = {
                        durationText = it
                        errorText = null
                    },
                    label = { Text("Часы") },
                    supportingText = { Text("Например, 8 или 2.5") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val normalized = durationText.trim().replace(',', '.')
                    val hours = normalized.toDoubleOrNull()
                    when {
                        normalized.isBlank() -> onConfirm("")
                        hours == null -> errorText = "Введи число часов"
                        hours <= 0.0 -> errorText = "Должно быть больше 0"
                        else -> onConfirm(normalized)
                    }
                }
            ) {
                Text("Готово")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onConfirm("") }) {
                    Text("Сбросить")
                }
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }
            }
        }
    )
}

private fun formatArrivalButtonText(arrivalTime: Long?): String {
    return arrivalTime?.let(::formatShortStopTimestamp) ?: "Дата и время"
}

private fun formatDurationButtonText(durationHoursText: String): String {
    return durationHoursText.trim()
        .takeIf { value -> value.isNotBlank() }
        ?.let { value -> "$value ч" }
        ?: "Длительность"
}

private fun formatShortStopTimestamp(timestamp: Long): String {
    return SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(timestamp))
}

private fun startOfDayUtcMillis(timeMillis: Long): Long {
    val local = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }.timeInMillis
}

private fun combineDateAndTime(dateUtcMillis: Long, hour: Int, minute: Int): Long {
    val utcDate = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = dateUtcMillis
    }
    return Calendar.getInstance().apply {
        clear()
        set(
            utcDate.get(Calendar.YEAR),
            utcDate.get(Calendar.MONTH),
            utcDate.get(Calendar.DAY_OF_MONTH),
            hour,
            minute,
            0
        )
    }.timeInMillis
}

private fun List<GeoPoint>.stableRoutePointKeys(routeId: String): List<String> {
    val occurrences = mutableMapOf<String, Int>()
    return map { point ->
        val baseKey = routePointKey(routeId, point)
        val occurrence = occurrences.getOrDefault(baseKey, 0)
        occurrences[baseKey] = occurrence + 1
        "$baseKey-$occurrence"
    }
}

private fun routePointKey(routeId: String, point: GeoPoint, fallbackIndex: Int? = null): String {
    return buildString {
        append(routeId)
        append("-gp-")
        append(java.lang.Double.doubleToLongBits(point.latitude))
        append('-')
        append(java.lang.Double.doubleToLongBits(point.longitude))
        if (fallbackIndex != null) {
            append("-fallback-")
            append(fallbackIndex)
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
