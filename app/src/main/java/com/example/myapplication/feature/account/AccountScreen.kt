package com.example.myapplication.feature.account

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.sync.SyncAction
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.format.formatTimestampOrDash

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    uiState: AccountUiState,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackupFromDocument: (Uri) -> Unit,
    onLogout: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogoutSuccess: () -> Unit
) {
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackupFromDocument(uri)
    }

    LaunchedEffect(uiState.logoutCompleted) {
        if (uiState.logoutCompleted) onLogoutSuccess()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Профиль") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                },
                actions = {
                    TextButton(onClick = onOpenSettings) { Text("Настройки") }
                }
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                AppEmptyState(
                    title = "Профиль загружается",
                    message = "Открываем профиль.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            !uiState.isAuthorized -> {
                AppEmptyState(
                    title = "Сессия не активна",
                    message = "Профиль недоступен. Выполни вход заново.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        AppSectionCard(
                            title = "Учетная запись",
                            subtitle = if (uiState.isGuestMode) {
                                "Сейчас открыт гостевой режим. Маршруты доступны без входа, синхронизация недоступна."
                            } else {
                                "Аккаунт для входа, синхронизации маршрутов и прогноза."
                            }
                        ) {
                            ProfileField(
                                "Режим",
                                if (uiState.isGuestMode) "Гостевой" else "Учетная запись"
                            )
                            ProfileField("Почта", uiState.email)
                            ProfileField(
                                "Последняя синхронизация",
                                uiState.lastSyncTimestamp?.let(::formatTimestampOrDash) ?: "Еще не выполнялась"
                            )
                        }
                    }

                    if (!uiState.isGuestMode) {
                        item {
                            AppSectionCard(
                                title = "Синхронизация",
                                subtitle = "Сохраняет маршруты между устройством и сервером."
                            ) {
                                ProfileField(
                                    "Состояние",
                                    if (uiState.pendingSyncCount > 0) {
                                        "Есть изменения для синхронизации"
                                    } else {
                                        "Данные актуальны"
                                    }
                                )
                                ProfileField(
                                    "Последняя синхронизация",
                                    uiState.lastSyncTimestamp?.let(::formatTimestampOrDash)
                                        ?: "Еще не выполнялась"
                                )
                                if (!uiState.syncPreviewErrorMessage.isNullOrBlank()) {
                                    AppMessageCard(
                                        message = uiState.syncPreviewErrorMessage,
                                        tone = MessageTone.Warning,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        AppSectionCard(
                            title = "Резервная копия",
                            subtitle = "Сохрани копию в Загрузки или восстанови из файла."
                        ) {
                            ProfileField(
                                "Последний экспорт",
                                uiState.backupExportedAt?.let(::formatTimestampOrDash) ?: "Еще не выполнялся"
                            )
                            ProfileField(
                                "Маршрутов в копии",
                                uiState.backupRouteCount.toString()
                            )
                            ProfileField(
                                "Остановок в копии",
                                uiState.backupWaypointCount.toString()
                            )
                            ProfileField(
                                "Прогнозов в копии",
                                uiState.backupForecastCount.toString()
                            )
                            Text(
                                text = if (uiState.backupFilePath != null) {
                                    "Резервная копия готова."
                                } else {
                                    "Резервная копия пока не создана."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onExportBackup,
                                    enabled = !uiState.isExportingBackup && !uiState.isImportingBackup && !uiState.isLoggingOut && !uiState.isSyncing,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (uiState.isExportingBackup) "Сохранение..." else "Сохранить")
                                }
                                OutlinedButton(
                                    onClick = {
                                        openDocumentLauncher.launch(arrayOf("application/json", "text/*"))
                                    },
                                    enabled = !uiState.isImportingBackup && !uiState.isExportingBackup && !uiState.isLoggingOut && !uiState.isSyncing,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (uiState.isImportingBackup) "Восстановление..." else "Восстановить")
                                }
                            }
                        }
                    }

                    item {
                        AppMessageCard(
                            message = if (uiState.isGuestMode) {
                                "Гость может работать с локальными маршрутами, прогнозами и резервными копиями. Для синхронизации нужен вход в учетную запись."
                            } else {
                                "Профиль хранит маршруты, резервные копии и состояние синхронизации."
                            },
                            tone = MessageTone.Neutral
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                enabled = !uiState.isGuestMode && !uiState.isSyncing && !uiState.isLoggingOut,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (uiState.isGuestMode) {
                                        "Войдите для синхронизации"
                                    } else if (uiState.isSyncing) {
                                        "Синхронизация..."
                                    } else {
                                        syncButtonLabel(uiState.nextSyncAction)
                                    }
                                )
                            }
                            Button(
                                onClick = onLogout,
                                enabled = !uiState.isLoggingOut && !uiState.isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (uiState.isLoggingOut) "Выход..." else "Выйти")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileField(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f)
        )
    }
}

private fun syncButtonLabel(action: SyncAction?): String {
    return when (action) {
        SyncAction.UPLOAD -> "Отправить данные"
        SyncAction.DOWNLOAD -> "Восстановить данные"
        SyncAction.NO_CHANGES -> "Проверить синхронизацию"
        null -> "Синхронизация"
    }
}
