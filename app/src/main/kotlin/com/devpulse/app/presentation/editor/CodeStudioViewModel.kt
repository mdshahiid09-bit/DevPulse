package com.devpulse.app.presentation.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.domain.model.GitOperationProgress
import com.devpulse.domain.model.GitStatusSummary
import com.devpulse.domain.model.LocalGitCommit
import com.devpulse.domain.model.LocalGitWorkspace
import com.devpulse.domain.model.Repository
import com.devpulse.domain.repository.LocalGitRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CodeStudioUiState(
    val workspaces: List<LocalGitWorkspace> = emptyList(),
    val remoteRepos: List<Repository> = emptyList(),
    val selectedWorkspace: LocalGitWorkspace? = null,
    val status: GitStatusSummary? = null,
    val branches: List<String> = emptyList(),
    val commits: List<LocalGitCommit> = emptyList(),
    val workingDiff: String = "",
    val cloneProgress: GitOperationProgress? = null,
    val isBusy: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class CodeStudioViewModel @Inject constructor(
    private val localGitRepository: LocalGitRepository,
    private val repoRepository: RepoRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CodeStudioUiState())
    val uiState: StateFlow<CodeStudioUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val ws = localGitRepository.listWorkspaces()
            val repos = repoRepository.observeCachedRepositories().first()
                .ifEmpty { repoRepository.fetchRepositories(perPage = 30).getOrDefault(emptyList()) }
            _uiState.update { it.copy(workspaces = ws, remoteRepos = repos) }
        }
    }

    fun cloneRepo(repo: Repository) {
        viewModelScope.launch {
            localGitRepository.cloneRepository(repo.ownerLogin, repo.name, repo.cloneUrl, repo.defaultBranch)
                .collect { progress ->
                    _uiState.update { it.copy(cloneProgress = progress) }
                    if (progress is GitOperationProgress.Completed) {
                        _uiState.update { it.copy(cloneProgress = null, snackbarMessage = progress.message) }
                        refresh()
                    } else if (progress is GitOperationProgress.Failed) {
                        _uiState.update { it.copy(cloneProgress = null, snackbarMessage = "Clone failed: ${progress.error}") }
                    }
                }
        }
    }

    fun initLocalRepo(name: String) {
        viewModelScope.launch {
            localGitRepository.initRepository(name)
                .onSuccess { ws ->
                    _uiState.update { it.copy(snackbarMessage = "Initialized local repo ${ws.name}") }
                    refresh()
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun openGitControl(ws: LocalGitWorkspace) {
        _uiState.update { it.copy(selectedWorkspace = ws) }
        reloadWorkspaceGit(ws.path)
    }

    fun closeGitControl() {
        _uiState.update { it.copy(selectedWorkspace = null, status = null, workingDiff = "") }
    }

    private fun reloadWorkspaceGit(path: String) {
        viewModelScope.launch {
            val status = localGitRepository.getStatus(path).getOrNull()
            val branches = localGitRepository.getBranches(path).getOrDefault(emptyList())
            val log = localGitRepository.getLog(path, 25).getOrDefault(emptyList())
            val diff = localGitRepository.getWorkingDiff(path).getOrDefault("")
            _uiState.update {
                it.copy(status = status, branches = branches, commits = log, workingDiff = diff)
            }
            refresh()
        }
    }

    fun stageFile(path: String) {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            localGitRepository.stageFile(ws.path, path)
                .onSuccess { reloadWorkspaceGit(ws.path) }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun stageAll() {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            localGitRepository.stageAll(ws.path)
                .onSuccess { reloadWorkspaceGit(ws.path) }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun unstageFile(path: String) {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            localGitRepository.unstageFile(ws.path, path)
                .onSuccess { reloadWorkspaceGit(ws.path) }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun commit(message: String) {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val settings = settingsRepository.observeSettings().first()
            localGitRepository.commit(ws.path, message, settings.gitUserName, settings.gitUserEmail)
                .onSuccess { sha ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = "Committed $sha") }
                    reloadWorkspaceGit(ws.path)
                }
                .onFailure { e -> _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) } }
        }
    }

    fun pull() {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            localGitRepository.pull(ws.path)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = msg) }
                    reloadWorkspaceGit(ws.path)
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) }
                    reloadWorkspaceGit(ws.path)
                }
        }
    }

    fun push() {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            localGitRepository.push(ws.path)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = msg) }
                    reloadWorkspaceGit(ws.path)
                }
                .onFailure { e -> _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) } }
        }
    }

    fun fetch() {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            localGitRepository.fetch(ws.path)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = msg) }
                    reloadWorkspaceGit(ws.path)
                }
                .onFailure { e -> _uiState.update { it.copy(isBusy = false, snackbarMessage = e.message) } }
        }
    }

    fun createBranch(name: String) {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            localGitRepository.createBranch(ws.path, name, checkout = true)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Switched to new branch $name") }
                    reloadWorkspaceGit(ws.path)
                }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun checkoutBranch(name: String) {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            localGitRepository.checkoutBranch(ws.path, name)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Checked out $name") }
                    reloadWorkspaceGit(ws.path)
                }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun mergeBranch(name: String) {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            localGitRepository.mergeBranch(ws.path, name)
                .onSuccess { msg ->
                    _uiState.update { it.copy(snackbarMessage = msg) }
                    reloadWorkspaceGit(ws.path)
                }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun resolveConflict(filePath: String, useOurs: Boolean) {
        val ws = _uiState.value.selectedWorkspace ?: return
        viewModelScope.launch {
            localGitRepository.resolveConflict(ws.path, filePath, useOurs)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Resolved $filePath (${if (useOurs) "Ours" else "Theirs"})") }
                    reloadWorkspaceGit(ws.path)
                }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    fun deleteWorkspace(ws: LocalGitWorkspace) {
        viewModelScope.launch {
            localGitRepository.deleteWorkspace(ws.path)
                .onSuccess {
                    _uiState.update { it.copy(selectedWorkspace = null, snackbarMessage = "Deleted local workspace ${ws.name}") }
                    refresh()
                }
                .onFailure { e -> _uiState.update { it.copy(snackbarMessage = e.message) } }
        }
    }

    suspend fun firstEditableFile(ws: LocalGitWorkspace): String {
        val files = localGitRepository.listFiles(ws.path, "").getOrDefault(emptyList())
        return files.firstOrNull { !it.isDirectory }?.relativePath ?: "README.md"
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
