package com.example.myapplication.feature.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SplashViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val settingsRepository = AppContainer.settingsRepository

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        checkSession()
    }

    fun checkSession() {
        viewModelScope.launch {
            _uiState.value = SplashUiState(isLoading = true)
            runCatching { settingsRepository.markAppLaunched() }
            runCatching { authRepository.hasActiveSession() }
                .onSuccess { hasSession ->
                    _uiState.value = SplashUiState(
                        isLoading = false,
                        destination = if (hasSession) SplashDestination.ROUTES else SplashDestination.LOGIN
                    )
                }
                .onFailure { error ->
                    _uiState.value = SplashUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Не удалось проверить mock-сессию"
                    )
                }
        }
    }
}
