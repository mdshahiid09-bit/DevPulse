package com.devpulse.app.presentation.workflows

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.BuildLogAnalysis
import com.devpulse.domain.model.WorkflowArtifact
import com.devpulse.domain.model.WorkflowJob
import com.devpulse.domain.repository.WorkflowRepository
import com.devpulse.domain.usecase.ParseBuildLogErrorsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RunDetailUiState(
    val jobsState: AsyncState<List<WorkflowJob>> = AsyncState.Loading,
    val selectedJobId: Long? = null,
    val logAnalysis: BuildLogAnalysis? = null,
    val isLoadingLogs: Boolean = false,
    val logError: String? = null,
    val logSearchQuery: String = "",
    val showErrorsOnly: Boolean = false,
    val artifacts: List<WorkflowArtifact> = emptyList(),
    val snackbarMessage: String? = null
)

@HiltViewModel
class RunDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workflowRepository: WorkflowRepository,
    private val parseBuildLogErrors: ParseBuildLogErrorsUseCase
) : ViewModel() {

    val owner: String = checkNotNull(savedStateHandle["owner"])
    val repo: String = checkNotNull(savedStateHandle["repo"])
    val runId: Long = checkNotNull(savedStateHandle["runId"])

    private val _uiState = MutableStateFlow(RunDetailUiState())
    val uiState: StateFlow<RunDetailUiState> = _uiState.asStateFlow()

    init {
        loadRun()
    }

    fun loadRun() {
        viewModelScope.launch {
            _uiState.update { it.copy(jobsState = AsyncState.Loading) }
            val artifacts = workflowRepository.getRunArtifacts(owner, repo, runId).getOrDefault(emptyList())
            workflowRepository.getRunJobs(owner, repo, runId)
                .onSuccess { jobs ->
                    if (jobs.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                jobsState = AsyncState.Empty("No jobs yet", "Waiting for GitHub Actions runner to start."),
                                artifacts = artifacts
                            )
                        }
                    } else {
                        val failedOrFirst = jobs.firstOrNull { it.conclusion == "failure" } ?: jobs.first()
                        _uiState.update {
                            it.copy(
                                jobsState = AsyncState.Success(jobs),
                                selectedJobId = failedOrFirst.id,
                                artifacts = artifacts
                            )
                        }
                        loadJobLogs(failedOrFirst.id)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            jobsState = AsyncState.Error(err.message ?: "Failed to load run jobs", err.stackTraceToString()),
                            artifacts = artifacts
                        )
                    }
                }
        }
    }

    fun loadJobLogs(jobId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedJobId = jobId, isLoadingLogs = true, logError = null) }
            workflowRepository.getJobLogs(owner, repo, jobId)
                .onSuccess { raw ->
                    val parsed = parseBuildLogErrors(raw)
                    _uiState.update { it.copy(isLoadingLogs = false, logAnalysis = parsed) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingLogs = false,
                            logAnalysis = null,
                            logError = err.message ?: "Logs unavailable while job is queued or expired"
                        )
                    }
                }
        }
    }

    fun onLogSearchChange(q: String) {
        _uiState.update { it.copy(logSearchQuery = q) }
    }

    fun toggleErrorsOnly() {
        _uiState.update { it.copy(showErrorsOnly = !it.showErrorsOnly) }
    }

    fun rerun(failedOnly: Boolean) {
        viewModelScope.launch {
            workflowRepository.rerunWorkflow(owner, repo, runId, failedOnly)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = if (failedOnly) "Re-running failed jobs" else "Re-running all jobs") }
                    loadRun()
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun cancelRun() {
        viewModelScope.launch {
            workflowRepository.cancelWorkflowRun(owner, repo, runId)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Cancel requested") }
                    loadRun()
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun deleteLogs() {
        viewModelScope.launch {
            workflowRepository.deleteWorkflowRunLogs(owner, repo, runId)
                .onSuccess {
                    _uiState.update { it.copy(logAnalysis = null, snackbarMessage = "Run logs deleted") }
                }
                .onFailure { err -> _uiState.update { it.copy(snackbarMessage = err.message) } }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
