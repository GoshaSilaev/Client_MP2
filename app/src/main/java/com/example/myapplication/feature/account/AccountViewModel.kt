package com.example.myapplication.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AccountViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository
    private val userProfilesRepository = AppContainer.userProfilesRepository
    private val getRoutesWithWaypointCountUseCase = AppContainer.getRoutesWithWaypointCountUseCase

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        observeCurrentUser()
    }

    fun logout() {
        if (_uiState.value.isLoggingOut) return

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoggingOut = true,
                    errorMessage = null,
                    logoutCompleted = false
                )
            }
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

    fun onLogoutHandled() {
        _uiState.update { state -> state.copy(logoutCompleted = false) }
    }

    private fun observeCurrentUser() {
        viewModelScope.launch {
            authRepository.currentUser.collectLatest { user ->
                if (user == null) {
                    _uiState.value = AccountUiState(
                        isLoading = false,
                        isAuthorized = false,
                        logoutCompleted = _uiState.value.logoutCompleted
                    )
                    return@collectLatest
                }

                _uiState.update { state ->
                    state.copy(
                        isLoading = true,
                        isAuthorized = true,
                        userId = user.id,
                        email = user.email,
                        lastSyncTimestamp = user.lastSyncTimestamp,
                        errorMessage = null
                    )
                }

                runCatching {
                    val persistedProfile = userProfilesRepository.getById(user.id)
                    val routes = getRoutesWithWaypointCountUseCase(user.id)
                    val waypointCount = routes.sumOf { item -> item.waypointCount }
                    AccountUiState(
                        isLoading = false,
                        isAuthorized = true,
                        userId = user.id,
                        email = user.email,
                        lastSyncTimestamp = persistedProfile?.lastSyncTimestamp ?: user.lastSyncTimestamp,
                        routeCount = routes.size,
                        waypointCount = waypointCount,
                        routeSummaries = routes
                            .sortedByDescending { item -> item.route.updatedAt }
                            .take(3)
                            .map { item ->
                                "${item.route.routeName} · точек ${item.waypointCount}"
                            }
                    )
                }.onSuccess { loadedState ->
                    _uiState.value = loadedState.copy(
                        isLoggingOut = _uiState.value.isLoggingOut,
                        logoutCompleted = _uiState.value.logoutCompleted
                    )
                }.onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Не удалось загрузить профиль"
                        )
                    }
                }
            }
        }
    }
}
