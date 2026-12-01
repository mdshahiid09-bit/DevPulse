package com.devpulse.app.presentation.workflows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.core.network.NetworkMonitor
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.WorkflowDefinition
import com.devpulse.domain.model.WorkflowDispatchInput
import com.devpulse.domain.model.WorkflowRun
import com.devpulse.domain.model.WorkflowStatusFilter
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.WorkflowRepository
import com.devpulse.domain.usecase.ParseWorkflowDispatchInputsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WorkflowsUiOptions(
    val repos: List<Repository> = emptyList(),
    val selectedRepo: Repository? = null,
    val workflows: List<WorkflowDefinition> = emptyList(),
    val statusFilter: WorkflowStatusFilter = WorkflowStatusFilter.ALL,
    val autoRefresh: Boolean = false,
    val dispatchTarget: WorkflowDefinition? = null,
    val dispatchInputs: List<WorkflowDispatchInput> = emptyList(),
    val isTriggering: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class WorkflowsViewModel @Inject constructor(
    private val repoRepository: RepoRepository,
    private val workflowRepository: WorkflowRepository,
    private val parseDispatchInputs: ParseWorkflowDispatchInputsUseCase,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val _options = MutableStateFlow(WorkflowsUiOptions())
    val options: StateFlow<WorkflowsUiOptions> = _options.asStateFlow()

    private val _rawRuns = MutableStateFlow<AsyncState<List<WorkflowRun>>>(AsyncState.Loading)

    val runsState: StateFlow<AsyncState<List<WorkflowRun>>> = combine(_rawRuns, _options) { state, opts ->
        when (state) {
            is AsyncState.Success -> {
                val filtered = state.data.filter { run ->
                    when (opts.statusFilter) {
                        WorkflowStatusFilter.ALL -> true
                        WorkflowStatusFilter.FAILED -> run.conclusion == "failure" || run.conclusion == "timed_out"
                        WorkflowStatusFilter.IN_PROGRESS -> run.status == "in_progress" || run.status == "queued"
                        WorkflowStatusFilter.SUCCESS -> run.conclusion == "success"
                    }
                }
                if (filtered.isEmpty()) {
                    AsyncState.Empty(
                        title = "No matching workflow runs",
                        message = "Try changing the status filter or trigger a workflow manually."
                    )
                } else {
                    state.copy(data = filtered)
                }
            }
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AsyncState.Loading)

    private var autoRefreshJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val prev = _rawRuns.value
            if (prev is AsyncState.Success) {
                _rawRuns.value = prev.copy(isRefreshing = true)
            } else {
                _rawRuns.value = AsyncState.Loading
            }

            val cachedRepos = repoRepository.observeCachedRepositories().first()
            val repos = repoRepository.fetchRepositories(perPage = 30).getOrElse { cachedRepos }
            _options.update { it.copy(repos = repos) }

            val selected = _options.value.selectedRepo
            val runsResult = if (selected != null) {
                val defs = workflowRepository.getWorkflows(selected.ownerLogin, selected.name).getOrDefault(emptyList())
                _options.update { it.copy(workflows = defs) }
                workflowRepository.getWorkflowRuns(selected.ownerLogin, selected.name)
            } else {
                workflowRepository.getAllRecentRuns(repos)
            }

            runsResult.onSuccess { runs ->
                _rawRuns.value = if (runs.isEmpty()) {
                    AsyncState.Empty("No Workflow Runs", "No GitHub Actions runs found yet.")
                } else {
                    AsyncState.Success(runs, isRefreshing = false)
                }
            }.onFailure { err ->
                val cachedRuns = workflowRepository.observeCachedRuns().first()
                if (cachedRuns.isNotEmpty()) {
                    _rawRuns.value = AsyncState.Success(cachedRuns, isRefreshing = false, isFromCache = true)
                } else {
                    _rawRuns.value = AsyncState.Error(
                        message = err.message ?: "Failed to load workflow runs",
                        details = err.stackTraceToString(),
                        isOffline = !isOnline.value
                    )
                }
            }
        }
    }

    fun selectRepo(repo: Repository?) {
        _options.update { it.copy(selectedRepo = repo, workflows = emptyList()) }
        refresh()
    }

    fun selectFilter(filter: WorkflowStatusFilter) {
        _options.update { it.copy(statusFilter = filter) }
    }

    fun toggleAutoRefresh(enabled: Boolean) {
        _options.update { it.copy(autoRefresh = enabled) }
        autoRefreshJob?.cancel()
        if (enabled) {
            autoRefreshJob = viewModelScope.launch {
                while (isActive) {
                    delay(10_000)
                    refresh()
                }
            }
        }
    }

    fun openDispatchSheet(workflow: WorkflowDefinition) {
        val repo = _options.value.selectedRepo ?: return
        viewModelScope.launch {
            _options.update { it.copy(dispatchTarget = workflow, dispatchInputs = emptyList()) }
            repoRepository.getFileContent(repo.ownerLogin, repo.name, workflow.path, repo.defaultBranch)
                .onSuccess { file ->
                    val inputs = parseDispatchInputs(file.content)
                    _options.update { it.copy(dispatchInputs = inputs) }
                }
        }
    }

    fun dismissDispatchSheet() {
        _options.update { it.copy(dispatchTarget = null, dispatchInputs = emptyList()) }
    }

    fun triggerDispatch(ref: String, inputs: Map<String, String>) {
        val repo = _options.value.selectedRepo ?: return
        val workflow = _options.value.dispatchTarget ?: return
        viewModelScope.launch {
            _options.update { it.copy(isTriggering = true) }
            workflowRepository.triggerWorkflowDispatch(repo.ownerLogin, repo.name, workflow.id, ref, inputs)
                .onSuccess {
                    _options.update {
                        it.copy(
                            isTriggering = false,
                            dispatchTarget = null,
                            snackbarMessage = "Triggered ${workflow.name} on $ref"
                        )
                    }
                    delay(1500)
                    refresh()
                }
                .onFailure { err ->
                    _options.update {
                        it.copy(isTriggering = false, snackbarMessage = err.message ?: "Dispatch failed")
                    }
                }
        }
    }

    fun clearSnackbar() {
        _options.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        autoRefreshJob?.cancel()
        super.onCleared()
    }
}
