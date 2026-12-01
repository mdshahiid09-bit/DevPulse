package com.devpulse.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.domain.model.AppSettings
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val activeAccount: StateFlow<GitHubAccount?> = authRepository.observeActiveAccount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isAccountLoaded: StateFlow<Boolean> = authRepository.observeAccounts()
        .map { true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val settings: StateFlow<AppSettings> = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val isSettingsLoaded: StateFlow<Boolean> = settingsRepository.observeSettings()
        .map { true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    suspend fun verifyPin(pin: String): Boolean = settingsRepository.verifyPin(pin)
}
