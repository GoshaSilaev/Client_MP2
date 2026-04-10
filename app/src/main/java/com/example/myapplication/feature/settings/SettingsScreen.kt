package com.example.myapplication.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onLogout: () -> Unit,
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Профиль",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (uiState.currentEmail.isBlank()) {
                            "Не авторизован"
                        } else {
                            uiState.currentEmail
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Технический режим",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Данные: mock/in-memory\nAPI: отключено\nСинхронизация: placeholder\nDataStore: placeholder",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            if (uiState.errorMessage != null) {
                Text(
                    text = uiState.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            Button(
                onClick = onLogout,
                enabled = !uiState.isLoggingOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) {
                Text(if (uiState.isLoggingOut) "Выход..." else "Выйти из аккаунта")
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
            onLogoutSuccess = {}
        )
    }
}
