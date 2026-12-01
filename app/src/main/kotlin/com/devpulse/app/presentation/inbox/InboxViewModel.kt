package com.devpulse.app.presentation.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.core.network.NetworkMonitor
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.CommitDiffFile
import com.devpulse.domain.model.InboxTab
import com.devpulse.domain.model.Issue
import com.devpulse.domain.model.IssueComment
import com.devpulse.domain.model.NotificationItem
import com.devpulse.domain.model.PullRequest
import com.devpulse.domain.model.PullRequestMergeMethod
import com.devpulse.domain.model.PullRequestReviewEvent
import com.devpulse.domain.model.Repository
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.DeveloperToolsRepository
import com.devpulse.domain.repository.InboxRepository
import com.devpulse.domain.repository.RepoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class InboxUiState(
    val selectedTab: InboxTab = InboxTab.PULL_REQUESTS,
    val repos: List<Repository> = emptyList(),
    val selectedRepo: Repository? = null,
    val prsState: AsyncState<List<PullRequest>> = AsyncState.Loading,
    val issuesState: AsyncState<List<Issue>> = AsyncState.Loading,
    val notificationsState: AsyncState<List<NotificationItem>> = AsyncState.Loading,
    val activePr: PullRequest? = null,
    val activePrFiles: List<CommitDiffFile> = emptyList(),
    val activeIssue: Issue? = null,
    val activeIssueComments: List<IssueComment> = emptyList(),
    val showCreatePrSheet: Boolean = false,
    val showCreateIssueSheet: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val isBusy: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val repoRepository: RepoRepository,
    private val inboxRepository: InboxRepository,
    private val devToolsRepository: DeveloperToolsRepository,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val _uiState = MutableStateFlow(InboxUiState())
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun selectTab(tab: InboxTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectRepo(repo: Repository?) {
        _uiState.update { it.copy(selectedRepo = repo) }
        refresh()
    }

    fun refresh(isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            val login = authRepository.observeActiveAccount().first()?.login ?: return@launch
            _uiState.update { it.copy(isRefreshing = isPullRefresh) }
            val repos = repoRepository.fetchRepositories(perPage = 30).getOrElse {
                repoRepository.observeCachedRepositories().first()
            }
            _uiState.update { it.copy(repos = repos) }
            val selected = _uiState.value.selectedRepo

            if (!isPullRefresh) {
                _uiState.update {
                    it.copy(
                        prsState = AsyncState.Loading,
                        issuesState = AsyncState.Loading,
                        notificationsState = AsyncState.Loading
                    )
                }
            }

            val prRes = if (selected != null) {
                inboxRepository.getPullRequests(selected.ownerLogin, selected.name)
            } else {
                inboxRepository.getMyPullRequests(login)
            }
            val issueRes = if (selected != null) {
                inboxRepository.getIssues(selected.ownerLogin, selected.name)
            } else {
                inboxRepository.getMyIssues(login)
            }
            val notifRes = inboxRepository.getNotifications(all = false)

            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    prsState = prRes.fold(
                        onSuccess = { list ->
                            if (list.isEmpty()) AsyncState.Empty("No Open PRs", "Create a pull request from any branch or repo.")
                            else AsyncState.Success(list)
                        },
                        onFailure = { e -> AsyncState.Error(e.message ?: "Failed to load PRs", isOffline = !isOnline.value) }
                    ),
                    issuesState = issueRes.fold(
                        onSuccess = { list ->
                            if (list.isEmpty()) AsyncState.Empty("No Open Issues", "Tap + New Issue to open an issue.")
                            else AsyncState.Success(list)
                        },
                        onFailure = { e -> AsyncState.Error(e.message ?: "Failed to load issues", isOffline = !isOnline.value) }
                    ),
                    notificationsState = notifRes.fold(
                        onSuccess = { list ->
                            if (list.isEmpty()) AsyncState.Empty("All Caught Up", "No unread GitHub notifications.")
                            else AsyncState.Success(list)
                        },
                        onFailure = { e -> AsyncState.Error(e.message ?: "Failed to load notifications", isOffline = !isOnline.value) }
                    )
                )
            }
        }
    }

    fun openPrDetail(pr: PullRequest) {
        val parts = pr.repoFullName.split("/")
        if (parts.size != 2) return
        viewModelScope.launch {
            _uiState.update { it.copy(activePr = pr, activePrFiles = emptyList(), isLoadingDetail = true) }
            inboxRepository.getPullRequestFiles(parts[0], parts[1], pr.number)
                .onSuccess { files -> _uiState.update { it.copy(activePrFiles = files, isLoadingDetail = false) } }
                .onFailure { e -> _uiState.update { it.copy(isLoadingDetail = false, snackbarMessage = e.message ?: "Failed to load PR files") } }
        }
    }

    fun closePullRequest(pr: PullRequest) {
        val parts = pr.repoFullName.split("/")
        if (parts.size != 2) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val nextState = if (pr.state == "open") "closed" else "open"
            devToolsRepository.updatePullRequestState(parts[0], parts[1], pr.number, nextState)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, activePr = null, snackbarMessage = "PR #${pr.number} $nextState") }
                    refresh(isPullRefresh = true)
                }
                .onFailure { e -> _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) } }
        }
    }

    fun closePrDetail() {
        _uiState.update { it.copy(activePr = null, activePrFiles = emptyList()) }
    }

    fun reviewPr(event: PullRequestReviewEvent, body: String) {
        val pr = _uiState.value.activePr ?: return
        val parts = pr.repoFullName.split("/")
        if (parts.size != 2) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            inboxRepository.submitPullRequestReview(parts[0], parts[1], pr.number, event, body)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = "Submitted ${event.label}") }
                }
                .onFailure { e -> _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) } }
        }
    }

    fun mergePr(method: PullRequestMergeMethod) {
        val pr = _uiState.value.activePr ?: return
        val parts = pr.repoFullName.split("/")
        if (parts.size != 2) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            inboxRepository.mergePullRequest(parts[0], parts[1], pr.number, method, null)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            activePr = null,
                            snackbarMessage = "Merged PR #${pr.number}"
                        )
                    }
                    refresh()
                }
                .onFailure { e -> _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) } }
        }
    }

    fun createPr(repo: Repository, title: String, body: String, head: String, base: String, draft: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            inboxRepository.createPullRequest(repo.ownerLogin, repo.name, title, body, head, base, draft)
                .onSuccess { pr ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            showCreatePrSheet = false,
                            snackbarMessage = "Created PR #${pr.number}"
                        )
                    }
                    refresh()
                }
                .onFailure { e -> _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) } }
        }
    }

    fun openIssueDetail(issue: Issue) {
        val parts = issue.repoFullName.split("/")
        if (parts.size != 2) return
        viewModelScope.launch {
            _uiState.update { it.copy(activeIssue = issue, activeIssueComments = emptyList(), isLoadingDetail = true) }
            inboxRepository.getIssueComments(parts[0], parts[1], issue.number)
                .onSuccess { comments -> _uiState.update { it.copy(activeIssueComments = comments, isLoadingDetail = false) } }
                .onFailure { e -> _uiState.update { it.copy(isLoadingDetail = false, snackbarMessage = e.message ?: "Failed to load comments") } }
        }
    }

    fun closeIssueDetail() {
        _uiState.update { it.copy(activeIssue = null, activeIssueComments = emptyList()) }
    }

    fun addIssueComment(body: String) {
        val issue = _uiState.value.activeIssue ?: return
        val parts = issue.repoFullName.split("/")
        if (parts.size != 2) return
        viewModelScope.launch {
            inboxRepository.addIssueComment(parts[0], parts[1], issue.number, body)
                .onSuccess { comment ->
                    _uiState.update {
                        it.copy(
                            activeIssueComments = it.activeIssueComments + comment,
                            snackbarMessage = "Comment posted"
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun toggleIssueState() {
        val issue = _uiState.value.activeIssue ?: return
        val parts = issue.repoFullName.split("/")
        if (parts.size != 2) return
        val nextState = if (issue.state == "open") "closed" else "open"
        viewModelScope.launch {
            inboxRepository.updateIssueState(parts[0], parts[1], issue.number, nextState)
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            activeIssue = updated,
                            snackbarMessage = "Issue #${updated.number} $nextState"
                        )
                    }
                    refresh()
                }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun createIssue(repo: Repository, title: String, body: String, labelsCsv: String) {
        val labels = labelsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            inboxRepository.createIssue(repo.ownerLogin, repo.name, title, body, labels)
                .onSuccess { created ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            showCreateIssueSheet = false,
                            snackbarMessage = "Created Issue #${created.number}"
                        )
                    }
                    refresh()
                }
                .onFailure { e -> _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) } }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            inboxRepository.markNotificationRead(id)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Marked as read") }
                    refresh(isPullRefresh = true)
                }
                .onFailure { e ->
                    _uiState.update { it.copy(snackbarMessage = e.message ?: "Failed to mark notification read") }
                }
        }
    }

    fun setCreatePrVisible(visible: Boolean) {
        _uiState.update { it.copy(showCreatePrSheet = visible) }
    }

    fun setCreateIssueVisible(visible: Boolean) {
        _uiState.update { it.copy(showCreateIssueSheet = visible) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
