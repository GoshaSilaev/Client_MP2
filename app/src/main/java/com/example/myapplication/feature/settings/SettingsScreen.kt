package com.example.myapplication.feature.settings

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.mock.MockForecastMode
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onDemoDataEnabledChange: (Boolean) -> Unit,
    onUseImperialUnitsChange: (Boolean) -> Unit,
    onMockForecastModeChange: (MockForecastMode) -> Unit,
    onLogoutSuccess: () -> Unit
) {
    LaunchedEffect(uiState.logoutCompleted) {
        if (uiState.logoutCompleted) onLogoutSuccess()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AppSectionCard(
                    title = "Профиль",
                    subtitle = "Сессия хранится локально в защищенном контуре и восстанавливается на старте приложения."
                ) {
                    Text(
                        text = if (uiState.currentEmail.isBlank()) {
                            "Не авторизован"
                        } else {
                            uiState.currentEmail
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            item {
                AppSectionCard(
                    title = "Локальные параметры",
                    subtitle = "Эти значения управляют локальным приложением и demo-сценариями прогноза."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Демо-данные")
                        Switch(
                            checked = uiState.demoDataEnabled,
                            enabled = !uiState.isUpdatingSettings,
                            onCheckedChange = onDemoDataEnabledChange
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Погодные единицы: mph / °F")
                        Switch(
                            checked = uiState.useImperialUnits,
                            enabled = !uiState.isUpdatingSettings,
                            onCheckedChange = onUseImperialUnitsChange
                        )
                    }
                    Text(
                        text = "Первый запуск: ${if (uiState.isFirstLaunch) "Да" else "Нет"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                AppSectionCard(
                    title = "Демо-прогноз",
                    subtitle = "Для гостевого режима и проверки ошибок можно принудительно гонять нужный сценарий: норма, внимание, пустой ответ и ошибка."
                ) {
                    Text(
                        text = "Активный режим: ${uiState.mockForecastMode.title}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MockForecastMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.mockForecastMode == mode,
                                onClick = { onMockForecastModeChange(mode) },
                                enabled = !uiState.isUpdatingSettings,
                                label = { Text(mode.title) }
                            )
                        }
                    }
                }
            }
            item {
                AppSectionCard(
                    title = "Контур интеграции",
                    subtitle = "Режим с аккаунтом использует backend, гостевой режим сохраняет локальный демо-контур."
                ) {
                    Text(
                        text = "Регистрация, вход и обновление прогноза для учетной записи идут через REST backend. Сохраненные маршруты, точки и последний прогноз остаются доступны локально.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (uiState.errorMessage != null) {
                item {
                    AppMessageCard(
                        message = uiState.errorMessage,
                        tone = MessageTone.Error
                    )
                }
            }

            item {
                Button(
                    onClick = onLogout,
                    enabled = !uiState.isLoggingOut && !uiState.isUpdatingSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (uiState.isLoggingOut) "Выход..." else "Выйти из аккаунта")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    MyApplicationTheme {
        SettingsScreen(
            uiState = SettingsUiState(currentEmail = "demo@route.app"),
            onBack = {},
            onLogout = {},
            onDemoDataEnabledChange = {},
            onUseImperialUnitsChange = {},
            onMockForecastModeChange = {},
            onLogoutSuccess = {}
        )
    }
}
