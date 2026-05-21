package com.example.myapplication.feature.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

class LoginViewModel : ViewModel() {

    private val authRepository = AppContainer.authRepository

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.value = _uiState.value.copy(
            email = value,
            errorMessage = null
        )
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(
            password = value,
            errorMessage = null
        )
    }

    fun login() {
        val state = _uiState.value
        if (state.email.isBlank() || state.password.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Заполните email и пароль")
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(
                isLoading = true,
                errorMessage = null,
                isLoginSuccessful = false
            )

            val result = authRepository.login(
                email = state.email,
                password = state.password
            )

            _uiState.value = if (result.isSuccess) {
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = null,
                    isLoginSuccessful = true
                )
            } else {
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull().loginErrorMessage(),
                    isLoginSuccessful = false
                )
            }
        }
    }

    fun continueAsGuest() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.value = state.copy(
                isLoading = true,
                errorMessage = null,
                isLoginSuccessful = false
            )

            val result = authRepository.continueAsGuest()
            _uiState.value = if (result.isSuccess) {
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = null,
                    isLoginSuccessful = true
                )
            } else {
                _uiState.value.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.toUserMessage("Не удалось открыть гостевой режим")
                        ?: "Не удалось открыть гостевой режим",
                    isLoginSuccessful = false
                )
            }
        }
    }

    fun onNavigationHandled() {
        _uiState.value = _uiState.value.copy(isLoginSuccessful = false)
    }

    private fun Throwable?.loginErrorMessage(): String {
        return when (this) {
            is HttpException -> when (code()) {
                400, 401, 403 -> "Неверный email или пароль."
                else -> toUserMessage(defaultMessage = "Не удалось войти.")
            }
            else -> this?.toUserMessage(
                defaultMessage = "Не удалось войти.",
                badRequestMessage = "Неверный email или пароль."
            ) ?: "Не удалось войти."
        }
    }
}
