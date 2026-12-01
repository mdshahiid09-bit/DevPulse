package com.devpulse.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.app.BuildConfig
import com.devpulse.core.network.NetworkMonitor
import com.devpulse.domain.model.ActivityEvent
import com.devpulse.domain.model.AppUpdateInfo
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.model.PullRequest
import com.devpulse.domain.model.RateLimitInfo
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.UpdateDownloadState
import com.devpulse.domain.model.WorkflowRun
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.InboxRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.SettingsRepository
import com.devpulse.domain.repository.UpdateRepository
import com.devpulse.domain.repository.WorkflowRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeDashboardData(
    val account: GitHubAccount,
    val pinnedRepos: List<Repository>,
    val recentRuns: List<WorkflowRun>,
    val openPrs: List<PullRequest>,
    val activities: List<ActivityEvent>
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val repoRepository: RepoRepository,
    private val workflowRepository: WorkflowRepository,
    private val inboxRepository: InboxRepository,
    private val updateRepository: UpdateRepository,
    private val settingsRepository: SettingsRepository,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val rateLimit: StateFlow<RateLimitInfo> = settingsRepository.observeRateLimit()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RateLimitInfo())

    val activeAccount: StateFlow<GitHubAccount?> = authRepository.observeActiveAccount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _dashboardState = MutableStateFlow<AsyncState<HomeDashboardData>>(AsyncState.Loading)
    val dashboardState: StateFlow<AsyncState<HomeDashboardData>> = _dashboardState.asStateFlow()

    private val _updateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val updateInfo: StateFlow<AppUpdateInfo?> = _updateInfo.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    init {
        viewModelScope.launch {
            authRepository.observeActiveAccount().collect { account ->
                if (account != null) {
                    refresh(account)
                }
            }
        }
        viewModelScope.launch {
            val settings = settingsRepository.observeSettings().first()
            if (settings.autoCheckUpdates) {
                checkUpdates()
            }
        }
    }

    fun refresh(accountOverride: GitHubAccount? = activeAccount.value) {
        val account = accountOverride ?: return
        viewModelScope.launch {
            val current = _dashboardState.value
            if (current is AsyncState.Success) {
                _dashboardState.value = current.copy(isRefreshing = true)
            } else {
                _dashboardState.value = AsyncState.Loading
            }

            val cachedRepos = repoRepository.observeCachedRepositories().first()
            val cachedRuns = workflowRepository.observeCachedRuns().first()

            val reposResult = repoRepository.fetchRepositories(perPage = 40)
            if (reposResult.isFailure && cachedRepos.isEmpty()) {
                val err = reposResult.exceptionOrNull()
                _dashboardState.value = AsyncState.Error(
                    message = err?.message ?: "Failed to load dashboard",
                    details = err?.stackTraceToString(),
                    isOffline = !isOnline.value
                )
                return@launch
            }

            val repos = reposResult.getOrElse { cachedRepos }
            val runs = workflowRepository.getAllRecentRuns(repos).getOrElse { cachedRuns }
            val prs = inboxRepository.getMyPullRequests(account.login).getOrDefault(emptyList())
            val events = repoRepository.getRecentActivity(account.login).getOrDefault(emptyList())
            val pinned = repos.filter { it.isPinned }.ifEmpty { repos.take(5) }

            _dashboardState.value = AsyncState.Success(
                data = HomeDashboardData(
                    account = account,
                    pinnedRepos = pinned,
                    recentRuns = runs.take(8),
                    openPrs = prs.take(6),
                    activities = events.take(10)
                ),
                isRefreshing = false,
                isFromCache = reposResult.isFailure
            )
        }
    }

    fun checkUpdates() {
        viewModelScope.launch {
            updateRepository.checkForUpdate(
                owner = BuildConfig.GITHUB_REPO_OWNER,
                repo = BuildConfig.GITHUB_REPO_NAME,
                currentVersion = BuildConfig.VERSION_NAME
            ).onSuccess { info ->
                if (info.isUpdateAvailable) {
                    _updateInfo.value = info
                }
            }.onFailure { err ->
                _snackbarMessage.value = "Update check failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    fun downloadUpdate() {
        val info = _updateInfo.value ?: return
        val url = info.apkDownloadUrl
        if (url.isNullOrBlank()) {
            _snackbarMessage.value = "No APK asset attached to release ${info.latestVersion}"
            return
        }
        val fileName = info.apkName ?: "DevPulse-${info.latestVersion}.apk"
        viewModelScope.launch {
            updateRepository.downloadApk(url, fileName).collect { state ->
                _downloadState.value = state
            }
        }
    }
}
