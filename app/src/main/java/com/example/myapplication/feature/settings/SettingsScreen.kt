package com.example.myapplication.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onDemoDataEnabledChange: (Boolean) -> Unit,
    onUseImperialUnitsChange: (Boolean) -> Unit,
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
                    subtitle = "Аккаунт для синхронизации и прогноза."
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
                    title = "Приложение",
                    subtitle = "Только настройки, которые влияют на работу."
                ) {
                    Text(
                        text = "Режим",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModeButton(
                            text = "Обычный",
                            selected = !uiState.demoDataEnabled,
                            enabled = !uiState.isUpdatingSettings,
                            onClick = { onDemoDataEnabledChange(false) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeButton(
                            text = "Debug",
                            selected = uiState.demoDataEnabled,
                            enabled = !uiState.isUpdatingSettings,
                            onClick = { onDemoDataEnabledChange(true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = if (uiState.demoDataEnabled) {
                            "Debug добавляет 3 тестовых маршрута и mock-прогноз для них. Обычные маршруты продолжают работать как раньше."
                        } else {
                            "Обычный режим не создает тестовые маршруты. Прогнозы идут через backend, если аккаунт подключен."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Мили и °F")
                        Switch(
                            checked = uiState.useImperialUnits,
                            enabled = !uiState.isUpdatingSettings,
                            onCheckedChange = onUseImperialUnitsChange
                        )
                    }
                    Text(
                        text = "Маршруты и последний прогноз остаются доступны на устройстве.",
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

@Composable
private fun ModeButton(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
        ) {
            Text(text)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
        ) {
            Text(text)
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
            onLogoutSuccess = {}
        )
    }
}
