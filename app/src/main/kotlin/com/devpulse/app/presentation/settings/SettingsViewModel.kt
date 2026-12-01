package com.devpulse.app.presentation.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.app.BuildConfig
import com.devpulse.core.network.NetworkMonitor
import com.devpulse.domain.model.AppSettings
import com.devpulse.domain.model.AppUpdateInfo
import com.devpulse.domain.model.DownloadItem
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.model.RateLimitInfo
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.ThemeMode
import com.devpulse.domain.model.UpdateDownloadState
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.DownloadRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.SettingsRepository
import com.devpulse.domain.repository.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class StorageUsageInfo(
    val gitWorkspacesBytes: Long = 0L,
    val cacheAndApksBytes: Long = 0L,
    val draftsBytes: Long = 0L
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val repoRepository: RepoRepository,
    private val updateRepository: UpdateRepository,
    private val downloadRepository: DownloadRepository,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val activeAccount: StateFlow<GitHubAccount?> = authRepository.observeActiveAccount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val cachedRepos: StateFlow<List<Repository>> = repoRepository.observeCachedRepositories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rateLimit: StateFlow<RateLimitInfo> = settingsRepository.observeRateLimit()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RateLimitInfo())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val _storageUsage = MutableStateFlow(StorageUsageInfo())
    val storageUsage: StateFlow<StorageUsageInfo> = _storageUsage.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    private val _updateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val updateInfo: StateFlow<AppUpdateInfo?> = _updateInfo.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        refreshStorageUsage()
        refreshDownloads()
    }

    fun refreshDownloads() {
        viewModelScope.launch {
            _downloads.value = downloadRepository.listDownloads()
        }
    }

    fun deleteDownload(item: DownloadItem) {
        viewModelScope.launch {
            downloadRepository.deleteDownload(item.localPath)
                .onSuccess {
                    refreshDownloads()
                    refreshStorageUsage()
                    _snackbarMessage.value = "Deleted ${item.fileName}"
                }
                .onFailure { err -> _snackbarMessage.value = err.message }
        }
    }

    fun exportDownloadToPublic(item: DownloadItem) {
        viewModelScope.launch {
            downloadRepository.exportToPublicDownloads(item.localPath, item.fileName, item.mimeType)
                .onSuccess { msg -> _snackbarMessage.value = msg }
                .onFailure { err -> _snackbarMessage.value = err.message }
        }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            val usage = withContext(Dispatchers.IO) {
                fun dirSize(dir: File): Long =
                    if (!dir.exists()) 0L else dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
                StorageUsageInfo(
                    gitWorkspacesBytes = dirSize(File(context.filesDir, "git_workspaces")),
                    cacheAndApksBytes = dirSize(context.cacheDir),
                    draftsBytes = dirSize(File(context.filesDir, "editor_drafts"))
                )
            }
            _storageUsage.value = usage
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(themeMode = mode) } }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(dynamicColor = enabled) } }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(biometricLockEnabled = enabled) } }
    }

    fun setPin(pin: String?) {
        viewModelScope.launch {
            settingsRepository.setPin(pin)
            _snackbarMessage.value = if (pin.isNullOrBlank()) "App PIN removed" else "App PIN saved"
        }
    }

    fun setAutoLockTimeout(seconds: Int) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(autoLockTimeoutSeconds = seconds) } }
    }

    fun setCiAlerts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(ciAlertsEnabled = enabled) } }
    }

    fun setPollInterval(minutes: Int) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(pollIntervalMinutes = minutes) } }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(autoCheckUpdates = enabled) } }
    }

    fun setPinnedWidgetRepo(fullName: String?) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(pinnedWidgetRepoFullName = fullName) } }
    }

    fun saveDeveloperPrefs(gitName: String, gitEmail: String, commitTemplate: String, fontSizeSp: Int, tabSize: Int, autoSave: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings {
                it.copy(
                    gitUserName = gitName.trim(),
                    gitUserEmail = gitEmail.trim(),
                    defaultCommitTemplate = commitTemplate,
                    editorFontSizeSp = fontSizeSp.coerceIn(10, 22),
                    editorTabSize = tabSize.coerceIn(2, 8),
                    editorAutoSave = autoSave
                )
            }
            _snackbarMessage.value = "Developer preferences saved"
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            settingsRepository.clearOfflineCache()
            refreshStorageUsage()
            _snackbarMessage.value = "Offline cache cleared"
        }
    }

    fun wipeAllData(onWiped: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.wipeAllData()
            refreshStorageUsage()
            _snackbarMessage.value = "All credentials, drafts, and workspaces wiped"
            onWiped()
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
