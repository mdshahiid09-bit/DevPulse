package com.devpulse.app.presentation.repos

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.CommitDiffFile
import com.devpulse.domain.model.DependabotAlertSummary
import com.devpulse.domain.model.DownloadItem
import com.devpulse.domain.model.GitHubPagesInfo
import com.devpulse.domain.model.InAppDownloadState
import com.devpulse.domain.model.ReleaseAsset
import com.devpulse.domain.model.ReleaseInfo
import com.devpulse.domain.model.RepoBranch
import com.devpulse.domain.model.RepoCollaborator
import com.devpulse.domain.model.RepoCommit
import com.devpulse.domain.model.RepoContentItem
import com.devpulse.domain.model.RepoSecret
import com.devpulse.domain.model.RepoTag
import com.devpulse.domain.model.RepoVisibility
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.UpdateRepoRequest
import com.devpulse.domain.model.WorkflowRun
import com.devpulse.domain.repository.DeveloperToolsRepository
import com.devpulse.domain.repository.DownloadRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.WorkflowRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RepoDetailUiState(
    val repoState: AsyncState<Repository> = AsyncState.Loading,
    val selectedBranch: String = "main",
    val branches: List<RepoBranch> = emptyList(),
    val readme: String = "",
    val currentPath: String = "",
    val contents: List<RepoContentItem> = emptyList(),
    val commits: List<RepoCommit> = emptyList(),
    val selectedCommitDiff: List<CommitDiffFile>? = null,
    val runs: List<WorkflowRun> = emptyList(),
    val releases: List<ReleaseInfo> = emptyList(),
    val tags: List<RepoTag> = emptyList(),
    val collaborators: List<RepoCollaborator> = emptyList(),
    val secrets: List<RepoSecret> = emptyList(),
    val dependabotAlerts: List<DependabotAlertSummary> = emptyList(),
    val dependabotNotice: String? = null,
    val pagesInfo: GitHubPagesInfo? = null,
    val isWatching: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingTab: Boolean = false,
    val isBusy: Boolean = false,
    val downloadState: InAppDownloadState = InAppDownloadState.Idle,
    val snackbarMessage: String? = null
)

@HiltViewModel
class RepoDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repoRepository: RepoRepository,
    private val workflowRepository: WorkflowRepository,
    private val devToolsRepository: DeveloperToolsRepository,
    private val downloadRepository: DownloadRepository
) : ViewModel() {

    val owner: String = checkNotNull(savedStateHandle["owner"])
    val repoName: String = checkNotNull(savedStateHandle["repo"])

    private val _uiState = MutableStateFlow(RepoDetailUiState())
    val uiState: StateFlow<RepoDetailUiState> = _uiState.asStateFlow()

    init {
        loadAll()
    }

    fun loadAll(isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isPullRefresh && it.repoState is AsyncState.Success) {
                    it.copy(isRefreshing = true)
                } else {
                    it.copy(repoState = AsyncState.Loading)
                }
            }
            repoRepository.getRepository(owner, repoName)
                .onSuccess { repo ->
                    val branch = _uiState.value.selectedBranch.takeIf { it != "main" } ?: repo.defaultBranch
                    _uiState.update { it.copy(repoState = AsyncState.Success(repo), selectedBranch = branch, isRefreshing = false) }
                    loadBranchData(branch)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            repoState = AsyncState.Error(
                                err.message ?: "Failed to load repository",
                                err.stackTraceToString()
                            )
                        )
                    }
                }
        }
    }

    fun loadBranchData(branch: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedBranch = branch, currentPath = "", isLoadingTab = true) }
            val branches = repoRepository.getBranches(owner, repoName).getOrDefault(emptyList())
            val readme = repoRepository.getReadme(owner, repoName, branch).getOrDefault("")
            val contents = repoRepository.getContents(owner, repoName, "", branch).getOrDefault(emptyList())
            val commits = repoRepository.getCommits(owner, repoName, branch).getOrDefault(emptyList())
            val runs = workflowRepository.getWorkflowRuns(owner, repoName).getOrDefault(emptyList())
            val releases = repoRepository.getReleases(owner, repoName).getOrDefault(emptyList())
            val tags = devToolsRepository.getTags(owner, repoName).getOrDefault(emptyList())
            val watching = devToolsRepository.isWatching(owner, repoName).getOrDefault(false)

            _uiState.update {
                it.copy(
                    branches = branches,
                    readme = readme,
                    contents = contents,
                    commits = commits,
                    runs = runs,
                    releases = releases,
                    tags = tags,
                    isWatching = watching,
                    isLoadingTab = false
                )
            }
        }
    }

    fun browsePath(path: String) {
        viewModelScope.launch {
            val branch = _uiState.value.selectedBranch
            repoRepository.getContents(owner, repoName, path, branch)
                .onSuccess { items ->
                    _uiState.update { it.copy(currentPath = path, contents = items) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "Failed to open folder") }
                }
        }
    }

    fun loadCommitDiff(sha: String) {
        viewModelScope.launch {
            repoRepository.getCommitDiff(owner, repoName, sha)
                .onSuccess { files -> _uiState.update { it.copy(selectedCommitDiff = files) } }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun clearCommitDiff() {
        _uiState.update { it.copy(selectedCommitDiff = null) }
    }

    fun toggleStar() {
        val current = (_uiState.value.repoState as? AsyncState.Success)?.data ?: return
        viewModelScope.launch {
            repoRepository.toggleStar(owner, repoName, current.isStarred)
                .onSuccess { nowStarred ->
                    val delta = if (nowStarred) 1 else -1
                    _uiState.update {
                        it.copy(
                            repoState = AsyncState.Success(
                                current.copy(
                                    isStarred = nowStarred,
                                    starsCount = (current.starsCount + delta).coerceAtLeast(0)
                                )
                            ),
                            snackbarMessage = if (nowStarred) "Starred ${current.fullName}" else "Unstarred ${current.fullName}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "Failed to update star") }
                }
        }
    }

    fun toggleWatch() {
        val currentlyWatching = _uiState.value.isWatching
        viewModelScope.launch {
            devToolsRepository.toggleWatch(owner, repoName, currentlyWatching)
                .onSuccess { nowWatching ->
                    _uiState.update {
                        it.copy(
                            isWatching = nowWatching,
                            snackbarMessage = if (nowWatching) "Watching $owner/$repoName" else "Unwatched $owner/$repoName"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message ?: "Failed to update watch status") }
                }
        }
    }

    fun togglePin() {
        val current = (_uiState.value.repoState as? AsyncState.Success)?.data ?: return
        viewModelScope.launch {
            repoRepository.togglePinRepository(current.fullName)
            _uiState.update {
                it.copy(
                    repoState = AsyncState.Success(current.copy(isPinned = !current.isPinned)),
                    snackbarMessage = if (!current.isPinned) "Pinned to Home" else "Unpinned from Home"
                )
            }
        }
    }

    fun forkRepo() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repoRepository.forkRepository(owner, repoName)
                .onSuccess { forked ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = "Forked to ${forked.fullName}") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) }
                }
        }
    }

    fun createBranch(newBranch: String) {
        val fromSha = _uiState.value.branches.firstOrNull { it.name == _uiState.value.selectedBranch }?.commitSha
            ?: _uiState.value.commits.firstOrNull()?.sha
            ?: return
        viewModelScope.launch {
            repoRepository.createBranch(owner, repoName, newBranch, fromSha)
                .onSuccess { created ->
                    _uiState.update { it.copy(snackbarMessage = "Created branch ${created.name}") }
                    loadBranchData(created.name)
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun createRelease(tag: String, title: String, body: String, prerelease: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repoRepository.createRelease(
                owner = owner,
                repo = repoName,
                tagName = tag,
                name = title,
                body = body,
                targetBranch = _uiState.value.selectedBranch,
                draft = false,
                prerelease = prerelease
            ).onSuccess { rel ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        releases = listOf(rel) + it.releases,
                        snackbarMessage = "Published release ${rel.tagName}"
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) }
            }
        }
    }

    fun loadAdminData() {
        viewModelScope.launch {
            val collabs = repoRepository.getCollaborators(owner, repoName).getOrDefault(emptyList())
            val secrets = repoRepository.getActionsSecrets(owner, repoName).getOrDefault(emptyList())
            val alertsRes = devToolsRepository.getDependabotAlerts(owner, repoName)
            val pages = devToolsRepository.getGitHubPages(owner, repoName).getOrNull()
            _uiState.update {
                it.copy(
                    collaborators = collabs,
                    secrets = secrets,
                    dependabotAlerts = alertsRes.getOrDefault(emptyList()),
                    dependabotNotice = alertsRes.exceptionOrNull()?.message,
                    pagesInfo = pages
                )
            }
        }
    }

    fun removeCollaborator(username: String) {
        viewModelScope.launch {
            devToolsRepository.removeCollaborator(owner, repoName, username)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            collaborators = it.collaborators.filterNot { c -> c.login == username },
                            snackbarMessage = "Removed @$username"
                        )
                    }
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun putSecret(name: String, value: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            devToolsRepository.putActionsSecret(owner, repoName, name, value)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = "Saved secret ${name.trim().uppercase()}") }
                    loadAdminData()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) } }
        }
    }

    fun deleteRelease(releaseId: Long) {
        viewModelScope.launch {
            devToolsRepository.deleteRelease(owner, repoName, releaseId)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            releases = it.releases.filterNot { r -> r.id == releaseId },
                            snackbarMessage = "Deleted release"
                        )
                    }
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun downloadReleaseAsset(asset: ReleaseAsset) {
        val url = "https://api.github.com/repos/$owner/$repoName/releases/assets/${asset.id}"
        startDownload(url = url, fileName = asset.name, mimeType = asset.contentType)
    }

    fun downloadSourceArchive(format: String, ref: String = _uiState.value.selectedBranch) {
        val ext = if (format == "zipball") "zip" else "tar.gz"
        val cleanRef = ref.replace("/", "-")
        val url = "https://api.github.com/repos/$owner/$repoName/$format/$ref"
        startDownload(url = url, fileName = "$repoName-$cleanRef.$ext", mimeType = null)
    }

    fun downloadRepoFile(item: RepoContentItem) {
        val url = item.downloadUrl
            ?: "https://api.github.com/repos/$owner/$repoName/contents/${item.path}?ref=${_uiState.value.selectedBranch}"
        startDownload(url = url, fileName = item.name, mimeType = null)
    }

    private fun startDownload(url: String, fileName: String, mimeType: String?) {
        viewModelScope.launch {
            downloadRepository.downloadFile(url = url, fileName = fileName, mimeType = mimeType)
                .collect { dl ->
                    _uiState.update { it.copy(downloadState = dl) }
                    if (dl is InAppDownloadState.Failed) {
                        _uiState.update { it.copy(snackbarMessage = dl.message) }
                    }
                }
        }
    }

    fun exportToPublicDownloads(item: DownloadItem) {
        viewModelScope.launch {
            downloadRepository.exportToPublicDownloads(item.localPath, item.fileName, item.mimeType)
                .onSuccess { msg -> _uiState.update { it.copy(snackbarMessage = msg) } }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun dismissDownloadBanner() {
        _uiState.update { it.copy(downloadState = InAppDownloadState.Idle) }
    }

    fun updateVisibility(visibility: RepoVisibility) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repoRepository.updateRepository(owner, repoName, UpdateRepoRequest(visibility = visibility))
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            repoState = AsyncState.Success(updated),
                            snackbarMessage = "Visibility updated to ${visibility.name.lowercase()}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) }
                }
        }
    }

    fun updateMetadata(newName: String, description: String, topicsCsv: String, defaultBranch: String, archived: Boolean) {
        val topics = topicsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repoRepository.updateRepository(
                owner,
                repoName,
                UpdateRepoRequest(
                    name = newName.takeIf { it.isNotBlank() && it != repoName },
                    description = description,
                    defaultBranch = defaultBranch.takeIf { it.isNotBlank() },
                    archived = archived,
                    topics = topics
                )
            ).onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        repoState = AsyncState.Success(updated),
                        snackbarMessage = "Repository settings saved"
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) }
            }
        }
    }

    fun addCollaborator(username: String, permission: String) {
        viewModelScope.launch {
            repoRepository.addCollaborator(owner, repoName, username, permission)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Invitation sent to @$username") }
                    loadAdminData()
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun deleteSecret(secretName: String) {
        viewModelScope.launch {
            repoRepository.deleteActionsSecret(owner, repoName, secretName)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            secrets = it.secrets.filterNot { s -> s.name == secretName },
                            snackbarMessage = "Deleted secret $secretName"
                        )
                    }
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun deleteRepository(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repoRepository.deleteRepository(owner, repoName)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false) }
                    onDeleted()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) }
                }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
