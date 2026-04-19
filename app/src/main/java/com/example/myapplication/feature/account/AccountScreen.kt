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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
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
import com.example.myapplication.data.sync.SyncAction
import com.example.myapplication.ui.components.AppEmptyState
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.AppSectionCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.format.formatTimestampOrDash
import com.example.myapplication.ui.theme.MyApplicationTheme
import androidx.compose.foundation.text.KeyboardOptions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    uiState: AccountUiState,
    onBack: () -> Unit,
    onEditableEmailChange: (String) -> Unit,
    onSaveProfile: () -> Unit,
    onSyncNow: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onExportBackupToDocument: (Uri) -> Unit,
    onImportBackupFromDocument: (Uri) -> Unit,
    onLogout: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogoutSuccess: () -> Unit
) {
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackupToDocument(uri)
    }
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
                    message = "Подтягиваем локальную сессию и статистику маршрутов.",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            !uiState.isAuthorized -> {
                AppEmptyState(
                    title = "Сессия не активна",
                    message = "Локальный профиль недоступен. Выполни вход заново.",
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
                                "Сейчас открыт гостевой режим. Локальные данные сохраняются на устройстве, синхронизация недоступна."
                            } else {
                                "Email можно обновить прямо здесь. Позже тот же экран сможет работать с серверным профилем."
                            }
                        ) {
                            ProfileField(
                                "Режим",
                                if (uiState.isGuestMode) "Гостевой" else "Учетная запись"
                            )
                            if (uiState.isGuestMode) {
                                ProfileField("Профиль", uiState.email)
                            } else {
                                OutlinedTextField(
                                    value = uiState.editableEmail,
                                    onValueChange = onEditableEmailChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Email") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email
                                    ),
                                    enabled = !uiState.isUpdatingProfile &&
                                        !uiState.isSyncing &&
                                        !uiState.isLoggingOut &&
                                        !uiState.isExportingBackup &&
                                        !uiState.isImportingBackup,
                                    isError = uiState.editableEmailError != null,
                                    supportingText = {
                                        Text(
                                            uiState.editableEmailError
                                                ?: "Локальный email профиля и будущей синхронизации."
                                        )
                                    }
                                )
                                OutlinedButton(
                                    onClick = onSaveProfile,
                                    enabled = canSaveProfile(uiState),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) {
                                    Text(
                                        if (uiState.isUpdatingProfile) {
                                            "Сохранение..."
                                        } else {
                                            "Сохранить профиль"
                                        }
                                    )
                                }
                            }
                            ProfileField("User ID", uiState.userId)
                            ProfileField(
                                "Последняя синхронизация",
                                uiState.lastSyncTimestamp?.let(::formatTimestampOrDash) ?: "Еще не выполнялась"
                            )
                        }
                    }

                    item {
                        AppSectionCard(
                            title = "Локальные данные",
                            subtitle = "Профиль показывает только то, что уже сохранено на устройстве."
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatsCard(
                                    title = "Маршрутов",
                                    value = uiState.routeCount.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                StatsCard(
                                    title = "Ключевых точек",
                                    value = uiState.waypointCount.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatsCard(
                                    title = "Прогнозов",
                                    value = uiState.forecastCount.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                StatsCard(
                                    title = "Ждут sync",
                                    value = if (uiState.isGuestMode) "—" else uiState.pendingSyncCount.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ProfileField(
                                "Состояние",
                                if (uiState.isGuestMode) "Гостевой режим"
                                else if (uiState.pendingSyncCount > 0) "Есть локальные изменения"
                                else "Синхронизировано"
                            )
                        }
                    }

                    if (!uiState.isGuestMode) {
                        item {
                            AppSectionCard(
                                title = "Состояние синхронизации",
                                subtitle = "Экран сравнивает локальные данные и сохраненный cloud snapshot."
                            ) {
                                ProfileField(
                                    "Следующее действие",
                                    describeNextSyncAction(uiState.nextSyncAction)
                                )
                                ProfileField(
                                    "Маршрутов в cloud",
                                    uiState.mockCloudRouteCount.toString()
                                )
                                ProfileField(
                                    "Точек в cloud",
                                    uiState.mockCloudWaypointCount.toString()
                                )
                                ProfileField(
                                    "Прогнозов в cloud",
                                    uiState.mockCloudForecastCount.toString()
                                )
                                ProfileField(
                                    "Последний контент",
                                    uiState.mockCloudLatestContentTimestamp?.let(::formatTimestampOrDash)
                                        ?: "Снимок пока отсутствует"
                                )
                                Text(
                                    text = uiState.mockCloudFilePath
                                        ?: "Файл mock cloud будет создан после первой sync",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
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
                            title = "Последние маршруты",
                            subtitle = "Список поможет быстро проверить, что local-first данные действительно подхватились."
                        ) {
                            if (uiState.routeSummaries.isEmpty()) {
                                Text(
                                    text = "Маршрутов пока нет",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                uiState.routeSummaries.forEach { summary ->
                                    Text(
                                        text = "• $summary",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        AppSectionCard(
                            title = "JSON backup",
                            subtitle = "Local export/import поверх mock API контура. Полезно для восстановления и ручной проверки данных."
                        ) {
                            ProfileField(
                                "Последний export",
                                uiState.backupExportedAt?.let(::formatTimestampOrDash) ?: "Еще не выполнялся"
                            )
                            ProfileField(
                                "Маршрутов в backup",
                                uiState.backupRouteCount.toString()
                            )
                            ProfileField(
                                "Точек в backup",
                                uiState.backupWaypointCount.toString()
                            )
                            ProfileField(
                                "Прогнозов в backup",
                                uiState.backupForecastCount.toString()
                            )
                            Text(
                                text = uiState.backupFilePath ?: "Файл backup пока не создан",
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
                                    Text(if (uiState.isExportingBackup) "Экспорт..." else "Export JSON")
                                }
                                OutlinedButton(
                                    onClick = onImportBackup,
                                    enabled = uiState.backupFilePath != null && !uiState.isImportingBackup && !uiState.isExportingBackup && !uiState.isLoggingOut && !uiState.isSyncing,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (uiState.isImportingBackup) "Импорт..." else "Import JSON")
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        createDocumentLauncher.launch(defaultBackupDocumentName(uiState.userId))
                                    },
                                    enabled = !uiState.isExportingBackup && !uiState.isImportingBackup && !uiState.isLoggingOut && !uiState.isSyncing,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (uiState.isExportingBackup) "Сохранение..." else "Save As")
                                }
                                OutlinedButton(
                                    onClick = {
                                        openDocumentLauncher.launch(arrayOf("application/json", "text/*"))
                                    },
                                    enabled = !uiState.isImportingBackup && !uiState.isExportingBackup && !uiState.isLoggingOut && !uiState.isSyncing,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (uiState.isImportingBackup) "Открытие..." else "Open JSON")
                                }
                            }
                        }
                    }

                    item {
                        AppMessageCard(
                            message = if (uiState.isGuestMode) {
                                "Гость может работать с локальными маршрутами, прогнозами и backup. Для sync нужен вход в учетную запись."
                            } else {
                                "Профиль уже хранит локальные данные, backup и состояние синхронизации. Следующий шаг потом можно связать с backend без смены экрана."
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
                                        "Sync недоступен"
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
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun StatsCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    AppSectionCard(
        title = value,
        subtitle = title,
        modifier = modifier
    ) {
        Text(
            text = "Локальный счетчик",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AccountScreenPreview() {
    MyApplicationTheme {
        AccountScreen(
            uiState = AccountUiState(
                isLoading = false,
                isAuthorized = true,
                userId = "demo-user-1",
                email = "demo@route.app",
                editableEmail = "demo@route.app",
                routeCount = 3,
                waypointCount = 8,
                routeSummaries = listOf(
                    "Карельский трек · точек 3",
                    "Ладожский берег · точек 2"
                )
            ),
            onBack = {},
            onEditableEmailChange = {},
            onSaveProfile = {},
            onSyncNow = {},
            onExportBackup = {},
            onImportBackup = {},
            onExportBackupToDocument = {},
            onImportBackupFromDocument = {},
            onLogout = {},
            onOpenSettings = {},
            onLogoutSuccess = {}
        )
    }
}

private fun canSaveProfile(uiState: AccountUiState): Boolean {
    if (uiState.isGuestMode) return false
    if (uiState.isUpdatingProfile || uiState.isSyncing || uiState.isLoggingOut || uiState.isExportingBackup || uiState.isImportingBackup) return false
    return uiState.editableEmail.trim().lowercase() != uiState.email.trim().lowercase()
}

private fun defaultBackupDocumentName(userId: String): String {
    val safeUserId = userId.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "user" }
    return "$safeUserId-routes-backup.json"
}

private fun describeNextSyncAction(action: SyncAction?): String {
    return when (action) {
        SyncAction.UPLOAD -> "Отправить локальные данные"
        SyncAction.DOWNLOAD -> "Восстановить данные"
        SyncAction.NO_CHANGES -> "Изменений нет"
        null -> "Состояние еще не рассчитано"
    }
}

private fun syncButtonLabel(action: SyncAction?): String {
    return when (action) {
        SyncAction.UPLOAD -> "Отправить данные"
        SyncAction.DOWNLOAD -> "Восстановить данные"
        SyncAction.NO_CHANGES -> "Проверить sync"
        null -> "Синхронизация"
    }
}
