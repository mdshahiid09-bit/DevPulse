package com.devpulse.app.presentation.repos

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.CommitDiffFile
import com.devpulse.domain.model.ReleaseInfo
import com.devpulse.domain.model.RepoBranch
import com.devpulse.domain.model.RepoCollaborator
import com.devpulse.domain.model.RepoCommit
import com.devpulse.domain.model.RepoContentItem
import com.devpulse.domain.model.RepoSecret
import com.devpulse.domain.model.RepoVisibility
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.UpdateRepoRequest
import com.devpulse.domain.model.WorkflowRun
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
    val collaborators: List<RepoCollaborator> = emptyList(),
    val secrets: List<RepoSecret> = emptyList(),
    val isBusy: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class RepoDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repoRepository: RepoRepository,
    private val workflowRepository: WorkflowRepository
) : ViewModel() {

    val owner: String = checkNotNull(savedStateHandle["owner"])
    val repoName: String = checkNotNull(savedStateHandle["repo"])

    private val _uiState = MutableStateFlow(RepoDetailUiState())
    val uiState: StateFlow<RepoDetailUiState> = _uiState.asStateFlow()

    init {
        loadAll()
    }

    fun loadAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(repoState = AsyncState.Loading) }
            repoRepository.getRepository(owner, repoName)
                .onSuccess { repo ->
                    val branch = _uiState.value.selectedBranch.takeIf { it != "main" } ?: repo.defaultBranch
                    _uiState.update { it.copy(repoState = AsyncState.Success(repo), selectedBranch = branch) }
                    loadBranchData(branch)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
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
            _uiState.update { it.copy(selectedBranch = branch, currentPath = "") }
            val branches = repoRepository.getBranches(owner, repoName).getOrDefault(emptyList())
            val readme = repoRepository.getReadme(owner, repoName, branch).getOrDefault("")
            val contents = repoRepository.getContents(owner, repoName, "", branch).getOrDefault(emptyList())
            val commits = repoRepository.getCommits(owner, repoName, branch).getOrDefault(emptyList())
            val runs = workflowRepository.getWorkflowRuns(owner, repoName).getOrDefault(emptyList())
            val releases = repoRepository.getReleases(owner, repoName).getOrDefault(emptyList())

            _uiState.update {
                it.copy(
                    branches = branches,
                    readme = readme,
                    contents = contents,
                    commits = commits,
                    runs = runs,
                    releases = releases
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
            _uiState.update { it.copy(collaborators = collabs, secrets = secrets) }
        }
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
