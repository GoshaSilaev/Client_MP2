package com.example.myapplication.feature.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.GuestSession
import com.example.myapplication.data.routes.RoutesRepository
import com.example.myapplication.data.settings.SettingsRepository
import com.example.myapplication.data.sync.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SplashViewModel(
    private val authRepository: AuthRepository = AppContainer.authRepository,
    private val settingsRepository: SettingsRepository = AppContainer.settingsRepository,
    private val syncRepository: SyncRepository = AppContainer.syncRepository,
    private val routesRepository: RoutesRepository = AppContainer.routesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        checkSession()
    }

    fun checkSession() {
        viewModelScope.launch {
            _uiState.value = SplashUiState(
                isLoading = true,
                statusMessage = "Проверяем локальную сессию..."
            )
            runCatching { settingsRepository.markAppLaunched() }
            runCatching {
                val hasSession = authRepository.hasActiveSession()
                if (!hasSession) {
                    return@runCatching SplashUiState(
                        isLoading = false,
                        destination = SplashDestination.LOGIN
                    )
                }

                val currentUser = authRepository.currentUser.value
                    ?: throw IllegalStateException("Активная сессия не восстановлена")
                var syncErrorMessage: String? = null
                if (!GuestSession.isGuest(currentUser) && shouldBootstrapSync(currentUser.id, currentUser.lastSyncTimestamp)) {
                    _uiState.value = SplashUiState(
                        isLoading = true,
                        statusMessage = "Восстанавливаем маршруты и остановки..."
                    )
                    syncRepository.syncAll()
                        .onFailure { error ->
                            syncErrorMessage = error.toUserMessage("Не удалось выполнить синхронизацию")
                        }
                }

                SplashUiState(
                    isLoading = false,
                    destination = SplashDestination.MAP_HOME,
                    errorMessage = syncErrorMessage
                )
            }.onSuccess { state ->
                _uiState.value = state
            }
                .onFailure { error ->
                    _uiState.value = SplashUiState(
                        isLoading = false,
                        errorMessage = error.toUserMessage("Не удалось проверить сессию")
                    )
                }
        }
    }

    private suspend fun shouldBootstrapSync(
        userId: String,
        lastSyncTimestamp: Long?
    ): Boolean {
        if (lastSyncTimestamp == null) return true
        return routesRepository.getRoutes(userId).isEmpty()
    }
}
