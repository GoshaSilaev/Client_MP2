package com.example.myapplication.feature.waypoints.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
    onSave: () -> Unit,
    onSaved: () -> Unit,
    onRetry: () -> Unit
) {
    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Редактирование точки") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Загрузка точки...")
                Button(onClick = onRetry, modifier = Modifier.padding(top = 10.dp)) {
                    Text("Обновить")
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                OutlinedTextField(
                    value = uiState.pointName,
                    onValueChange = onPointNameChange,
                    label = { Text("Название точки") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = uiState.estimatedArrivalText,
                    onValueChange = onEstimatedArrivalChange,
                    label = { Text("Время прохождения (epoch millis)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = uiState.latitudeText,
                    onValueChange = onLatitudeChange,
                    label = { Text("Широта") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = uiState.longitudeText,
                    onValueChange = onLongitudeChange,
                    label = { Text("Долгота") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )

                if (uiState.errorMessage != null) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                Button(
                    onClick = onSave,
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                ) {
                    Text(if (uiState.isSaving) "Сохранение..." else "Сохранить")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WaypointEditPreview() {
    MyApplicationTheme {
        WaypointEditScreen(
            uiState = WaypointEditUiState(
                isLoading = false,
                pointName = "Смотровая площадка",
                estimatedArrivalText = "1760000000000",
                latitudeText = "61.7921",
                longitudeText = "34.4022"
            ),
            onBack = {},
            onPointNameChange = {},
            onEstimatedArrivalChange = {},
            onLatitudeChange = {},
            onLongitudeChange = {},
            onSave = {},
            onSaved = {},
            onRetry = {}
        )
    }
}
