package com.example.myapplication.feature.splash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.components.AppMessageCard
import com.example.myapplication.ui.components.MessageTone
import com.example.myapplication.ui.theme.MyApplicationTheme

@Composable
fun SplashScreen(
    uiState: SplashUiState,
    onRetry: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToRoutes: () -> Unit
) {
    LaunchedEffect(uiState.destination) {
        when (uiState.destination) {
            SplashDestination.LOGIN -> onNavigateToLogin()
            SplashDestination.ROUTES -> onNavigateToRoutes()
            null -> Unit
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Планировщик маршрутов",
            style = MaterialTheme.typography.headlineSmall
        )
        if (uiState.isLoading) {
            CircularProgressIndicator(modifier = Modifier.padding(top = 18.dp))
            Text(
                text = "Инициализация локальной сессии и восстановление сохраненных данных...",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 16.dp)
            )
        } else if (uiState.errorMessage != null) {
            AppMessageCard(
                message = uiState.errorMessage,
                tone = MessageTone.Error,
                modifier = Modifier.padding(top = 18.dp)
            )
            Button(
                onClick = onRetry,
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text("Повторить")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenLoadingPreview() {
    MyApplicationTheme {
        SplashScreen(
            uiState = SplashUiState(isLoading = true),
            onRetry = {},
            onNavigateToLogin = {},
            onNavigateToRoutes = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenErrorPreview() {
    MyApplicationTheme {
        SplashScreen(
            uiState = SplashUiState(
                isLoading = false,
                errorMessage = "Ошибка инициализации"
            ),
            onRetry = {},
            onNavigateToLogin = {},
            onNavigateToRoutes = {}
        )
    }
}
