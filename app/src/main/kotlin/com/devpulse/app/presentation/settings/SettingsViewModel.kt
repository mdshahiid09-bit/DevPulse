package com.devpulse.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.app.BuildConfig
import com.devpulse.domain.model.AppSettings
import com.devpulse.domain.model.AppUpdateInfo
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.ThemeMode
import com.devpulse.domain.model.UpdateDownloadState
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.SettingsRepository
import com.devpulse.domain.repository.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val repoRepository: RepoRepository,
    private val updateRepository: UpdateRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val activeAccount: StateFlow<GitHubAccount?> = authRepository.observeActiveAccount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val cachedRepos: StateFlow<List<Repository>> = repoRepository.observeCachedRepositories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _updateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val updateInfo: StateFlow<AppUpdateInfo?> = _updateInfo.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(themeMode = mode) } }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(dynamicColor = enabled) } }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(biometricLockEnabled = enabled) } }
    }

    fun setCiAlerts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(ciAlertsEnabled = enabled) } }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(autoCheckUpdates = enabled) } }
    }

    fun setPinnedWidgetRepo(fullName: String?) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(pinnedWidgetRepoFullName = fullName) } }
    }

    fun clearCache() {
        viewModelScope.launch {
            settingsRepository.clearOfflineCache()
            _snackbarMessage.value = "Offline cache cleared"
        }
    }

    fun checkForUpdate() {
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            updateRepository.checkForUpdate(
                owner = BuildConfig.GITHUB_REPO_OWNER,
                repo = BuildConfig.GITHUB_REPO_NAME,
                currentVersion = BuildConfig.VERSION_NAME
            ).onSuccess { info ->
                _isCheckingUpdate.value = false
                _updateInfo.value = info
                _snackbarMessage.value = if (info.isUpdateAvailable) {
                    "New release ${info.latestVersion} available!"
                } else {
                    "You are on the latest version (${info.currentVersion})"
                }
            }.onFailure { err ->
                _isCheckingUpdate.value = false
                _snackbarMessage.value = err.message ?: "Could not check for updates"
            }
        }
    }

    fun downloadUpdate() {
        val info = _updateInfo.value ?: return
        val url = info.apkDownloadUrl ?: run {
            _snackbarMessage.value = "No APK asset attached to ${info.latestVersion}"
            return
        }
        val fileName = info.apkName ?: "DevPulse-${info.latestVersion}.apk"
        viewModelScope.launch {
            updateRepository.downloadApk(url, fileName).collect { state ->
                _downloadState.value = state
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }
}
