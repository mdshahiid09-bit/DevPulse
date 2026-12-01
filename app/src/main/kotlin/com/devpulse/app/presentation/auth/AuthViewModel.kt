package com.devpulse.app.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.app.BuildConfig
import com.devpulse.domain.model.DeviceCodeChallenge
import com.devpulse.domain.model.DeviceFlowPollResult
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.SettingsRepository
import com.devpulse.domain.usecase.PkceChallenge
import com.devpulse.domain.usecase.PkceGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val selectedTab: Int = 0,
    val patToken: String = "",
    val hostUrl: String = "https://api.github.com",
    val oauthClientId: String = BuildConfig.OAUTH_CLIENT_ID,
    val pkceChallenge: PkceChallenge? = null,
    val deviceChallenge: DeviceCodeChallenge? = null,
    val isLoading: Boolean = false,
    val isPollingDeviceFlow: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val accounts: StateFlow<List<GitHubAccount>> = authRepository.observeAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeAccount: StateFlow<GitHubAccount?> = authRepository.observeActiveAccount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            val savedClientId = settingsRepository.observeSettings().first().customOAuthClientId
            if (savedClientId.isNotBlank()) {
                _uiState.update { it.copy(oauthClientId = savedClientId) }
            }
        }
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index, errorMessage = null, statusMessage = null) }
    }

    fun onPatChange(value: String) {
        _uiState.update { it.copy(patToken = value, errorMessage = null) }
    }

    fun onHostUrlChange(value: String) {
        _uiState.update { it.copy(hostUrl = value, errorMessage = null) }
    }

    fun onClientIdChange(value: String) {
        _uiState.update { it.copy(oauthClientId = value, errorMessage = null) }
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(customOAuthClientId = value.trim()) }
        }
    }

    fun preparePkceBrowserAuth(): PkceChallenge {
        val pkce = PkceGenerator.generate()
        _uiState.update { it.copy(pkceChallenge = pkce, errorMessage = null) }
        return pkce
    }

    fun loginWithPat(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.patToken.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a GitHub Personal Access Token") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            authRepository.loginWithPat(state.patToken, state.hostUrl)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            patToken = "",
                            statusMessage = "Signed in as @${res.account.login}"
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Authentication failed")
                    }
                }
        }
    }

    fun startDeviceFlow(onAuthorized: () -> Unit) {
        val clientId = _uiState.value.oauthClientId.trim()
        if (clientId.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Enter a GitHub OAuth App Client ID first (enable Device Flow in GitHub OAuth App settings).")
            }
            return
        }
        pollJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            authRepository.startDeviceFlow(clientId)
                .onSuccess { challenge ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            deviceChallenge = challenge,
                            isPollingDeviceFlow = true,
                            statusMessage = "Enter code ${challenge.userCode} in browser"
                        )
                    }
                    beginDevicePolling(clientId, challenge, onAuthorized)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Could not start Device Flow")
                    }
                }
        }
    }

    fun cancelDeviceFlow() {
        pollJob?.cancel()
        _uiState.update {
            it.copy(isPollingDeviceFlow = false, deviceChallenge = null, statusMessage = "Device login cancelled")
        }
    }

    private fun beginDevicePolling(
        clientId: String,
        challenge: DeviceCodeChallenge,
        onAuthorized: () -> Unit
    ) {
        pollJob = viewModelScope.launch {
            var intervalSec = challenge.intervalSeconds.coerceAtLeast(5) + 1
            while (isActive) {
                delay(intervalSec * 1000L)
                val result = authRepository.pollDeviceFlowToken(clientId, challenge.deviceCode)
                result.onSuccess { pollResult ->
                    when (pollResult) {
                        is DeviceFlowPollResult.Authorized -> {
                            _uiState.update {
                                it.copy(
                                    isPollingDeviceFlow = false,
                                    deviceChallenge = null,
                                    statusMessage = "Signed in as @${pollResult.result.account.login}"
                                )
                            }
                            onAuthorized()
                            return@launch
                        }
                        DeviceFlowPollResult.SlowDown -> {
                            intervalSec += 5
                        }
                        DeviceFlowPollResult.Pending -> Unit
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isPollingDeviceFlow = false,
                            deviceChallenge = null,
                            errorMessage = err.message ?: "Device authorization failed"
                        )
                    }
                    return@launch
                }
            }
        }
    }

    fun handleOAuthRedirectCode(code: String, onSuccess: () -> Unit) {
        val state = _uiState.value
        val verifier = state.pkceChallenge?.codeVerifier
        if (state.oauthClientId.isBlank() || verifier.isNullOrBlank()) {
            _uiState.update {
                it.copy(errorMessage = "OAuth Client ID and active PKCE session are required. Please start Browser OAuth from this screen.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            authRepository.exchangeOAuthCode(
                clientId = state.oauthClientId,
                code = code,
                redirectUri = "devpulse://oauth-callback",
                codeVerifier = verifier
            ).onSuccess { res ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        pkceChallenge = null,
                        statusMessage = "Signed in via browser as @${res.account.login}"
                    )
                }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "OAuth exchange failed")
                }
            }
        }
    }

    fun switchAccount(accountId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            authRepository.switchAccount(accountId)
            onDone()
        }
    }

    fun removeAccount(accountId: Long) {
        viewModelScope.launch {
            authRepository.removeAccount(accountId)
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        super.onCleared()
    }
}
