package com.example.myapplication.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository

    private val _uiState = MutableStateFlow(
        SettingsUiState(currentEmail = authRepository.currentUser.value?.email.orEmpty())
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun logout() {
        if (_uiState.value.isLoggingOut) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoggingOut = true,
                errorMessage = null,
                logoutCompleted = false
            )
            runCatching { authRepository.logout() }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isLoggingOut = false,
                        logoutCompleted = true
                    )
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoggingOut = false,
                        errorMessage = error.message ?: "Ошибка выхода из аккаунта"
                    )
                }
        }
    }

    fun onLogoutHandled() {
        _uiState.value = _uiState.value.copy(logoutCompleted = false)
    }
}
