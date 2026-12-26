package com.example.homeservice.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.homeservice.data.model.AuthSession
import com.example.homeservice.data.repository.AuthRepository
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _sessionState = MutableStateFlow<UiState<AuthSession?>>(UiState.Idle)
    val sessionState: StateFlow<UiState<AuthSession?>> = _sessionState.asStateFlow()

    private val _loginState = MutableStateFlow<UiState<AuthSession>>(UiState.Idle)
    val loginState: StateFlow<UiState<AuthSession>> = _loginState.asStateFlow()

    private val _registerState = MutableStateFlow<UiState<AuthSession>>(UiState.Idle)
    val registerState: StateFlow<UiState<AuthSession>> = _registerState.asStateFlow()

    private val _resetPasswordState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val resetPasswordState: StateFlow<UiState<Unit>> = _resetPasswordState.asStateFlow()

    fun checkSession() {
        if (!repository.hasLoggedInUser()) {
            _sessionState.value = UiState.Success(null)
            return
        }
        viewModelScope.launch {
            _sessionState.value = UiState.Loading
            repository.loadCurrentSession(forceRefreshToken = true)
                .onSuccess { session -> _sessionState.value = UiState.Success(session) }
                .onFailure { error -> _sessionState.value = UiState.Error(error.message ?: "Lỗi tải phiên đăng nhập.") }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _loginState.value = UiState.Loading
            repository.login(email, password)
                .onSuccess { session -> _loginState.value = UiState.Success(session) }
                .onFailure { error -> _loginState.value = UiState.Error(error.message ?: "Đăng nhập thất bại.") }
        }
    }

    fun register(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        role: String
    ) {
        viewModelScope.launch {
            _registerState.value = UiState.Loading
            repository.register(fullName, email, phone, password, role)
                .onSuccess { session -> _registerState.value = UiState.Success(session) }
                .onFailure { error -> _registerState.value = UiState.Error(error.message ?: "Đăng ký thất bại.") }
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _resetPasswordState.value = UiState.Loading
            repository.sendPasswordReset(email)
                .onSuccess { _resetPasswordState.value = UiState.Success(Unit) }
                .onFailure { error -> _resetPasswordState.value = UiState.Error(error.message ?: "Gửi email thất bại.") }
        }
    }

    fun logout() {
        repository.logout()
        _sessionState.value = UiState.Success(null)
    }

    fun resetLoginState() {
        _loginState.value = UiState.Idle
    }

    fun resetRegisterState() {
        _registerState.value = UiState.Idle
    }

    fun resetForgotPasswordState() {
        _resetPasswordState.value = UiState.Idle
    }
}
