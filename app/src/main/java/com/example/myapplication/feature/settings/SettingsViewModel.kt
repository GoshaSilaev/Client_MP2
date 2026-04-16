package com.example.myapplication.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.mock.MockForecastMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val settingsRepository = AppContainer.settingsRepository

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        observeAuth()
        observeSettings()
    }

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
                    _uiState.update { state ->
                        state.copy(
                            isLoggingOut = false,
                            logoutCompleted = true
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            isLoggingOut = false,
                            errorMessage = error.message ?: "Ошибка выхода из аккаунта"
                        )
                    }
                }
        }
    }

    fun onDemoDataEnabledChange(enabled: Boolean) {
        updateSettings { settingsRepository.setDemoDataEnabled(enabled) }
    }

    fun onUseImperialUnitsChange(enabled: Boolean) {
        updateSettings { settingsRepository.setUseImperialUnits(enabled) }
    }

    fun onMockForecastModeChange(mode: MockForecastMode) {
        updateSettings { settingsRepository.setMockForecastMode(mode) }
    }

    fun onLogoutHandled() {
        _uiState.value = _uiState.value.copy(logoutCompleted = false)
    }

    private fun observeAuth() {
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _uiState.update { state ->
                    state.copy(currentEmail = GuestSession.displayEmail(user))
                }
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { state ->
                    state.copy(
                        isFirstLaunch = settings.isFirstLaunch,
                        demoDataEnabled = settings.demoDataEnabled,
                        useImperialUnits = settings.useImperialUnits,
                        mockForecastMode = settings.mockForecastMode
                    )
                }
            }
        }
    }

    private fun updateSettings(action: suspend () -> Unit) {
        if (_uiState.value.isUpdatingSettings) return
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isUpdatingSettings = true,
                    errorMessage = null
                )
            }
            runCatching { action() }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(errorMessage = error.message ?: "Ошибка обновления настроек")
                    }
                }
            _uiState.update { state -> state.copy(isUpdatingSettings = false) }
        }
    }
}
