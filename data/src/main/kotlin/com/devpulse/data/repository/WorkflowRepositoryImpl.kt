package com.devpulse.data.repository

import com.devpulse.data.local.WorkflowRunDao
import com.devpulse.data.remote.GitHubApiService
import com.devpulse.data.remote.dto.WorkflowDispatchBodyDto
import com.devpulse.data.remote.toDomain
import com.devpulse.data.remote.toEntity
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.WorkflowArtifact
import com.devpulse.domain.model.WorkflowDefinition
import com.devpulse.domain.model.WorkflowJob
import com.devpulse.domain.model.WorkflowRun
import com.devpulse.domain.repository.WorkflowRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class WorkflowRepositoryImpl @Inject constructor(
    private val api: GitHubApiService,
    private val workflowRunDao: WorkflowRunDao
) : WorkflowRepository {

    override fun observeCachedRuns(): Flow<List<WorkflowRun>> =
        workflowRunDao.observeRuns().map { list -> list.map { it.toDomain() } }

    override suspend fun getWorkflows(owner: String, repo: String): Result<List<WorkflowDefinition>> = runCatching {
        api.getWorkflows(owner, repo).workflows.map { it.toDomain() }
    }

    override suspend fun getWorkflowRuns(owner: String, repo: String): Result<List<WorkflowRun>> = runCatching {
        val fullName = "$owner/$repo"
        val runs = api.getWorkflowRuns(owner, repo).workflowRuns.map { it.toDomain(fullName) }
        workflowRunDao.insertRuns(runs.map { it.toEntity() })
        runs
    }

    override suspend fun getAllRecentRuns(repos: List<Repository>): Result<List<WorkflowRun>> = runCatching {
        val targetRepos = repos.take(12)
        val combined = coroutineScope {
            targetRepos.map { repo ->
                async {
                    runCatching {
                        api.getWorkflowRuns(repo.ownerLogin, repo.name, perPage = 10)
                            .workflowRuns
                            .map { it.toDomain(repo.fullName) }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }.sortedByDescending { it.createdAt }
        if (combined.isNotEmpty()) {
            workflowRunDao.insertRuns(combined.map { it.toEntity() })
        }
        combined
    }

    override suspend fun getRunJobs(owner: String, repo: String, runId: Long): Result<List<WorkflowJob>> = runCatching {
        api.getRunJobs(owner, repo, runId).jobs.map { it.toDomain() }
    }

    override suspend fun getJobLogs(owner: String, repo: String, jobId: Long): Result<String> = runCatching {
        val resp = api.getJobLogs(owner, repo, jobId)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Logs unavailable (${resp.code()}): ${resp.message()}")
        }
        resp.body()?.string() ?: ""
    }

    override suspend fun triggerWorkflowDispatch(
        owner: String,
        repo: String,
        workflowId: Long,
        ref: String,
        inputs: Map<String, String>
    ): Result<Unit> = runCatching {
        val resp = api.dispatchWorkflow(owner, repo, workflowId, WorkflowDispatchBodyDto(ref, inputs))
        if (!resp.isSuccessful) {
            throw IllegalStateException("Workflow dispatch failed (${resp.code()}): ${resp.message()}")
        }
    }

    override suspend fun rerunWorkflow(
        owner: String,
        repo: String,
        runId: Long,
        failedOnly: Boolean
    ): Result<Unit> = runCatching {
        val resp = if (failedOnly) api.rerunFailedJobs(owner, repo, runId) else api.rerunAllJobs(owner, repo, runId)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Rerun failed (${resp.code()}): ${resp.message()}")
        }
    }

    override suspend fun cancelWorkflowRun(owner: String, repo: String, runId: Long): Result<Unit> = runCatching {
        val resp = api.cancelRun(owner, repo, runId)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Cancel failed (${resp.code()}): ${resp.message()}")
        }
    }

    override suspend fun deleteWorkflowRunLogs(owner: String, repo: String, runId: Long): Result<Unit> = runCatching {
        val resp = api.deleteRunLogs(owner, repo, runId)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Delete logs failed (${resp.code()}): ${resp.message()}")
        }
    }

    override suspend fun getRunArtifacts(owner: String, repo: String, runId: Long): Result<List<WorkflowArtifact>> = runCatching {
        api.getRunArtifacts(owner, repo, runId).artifacts.map { it.toDomain() }
    }
}
