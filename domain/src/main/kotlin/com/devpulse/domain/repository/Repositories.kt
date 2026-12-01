package com.devpulse.domain.repository

import com.devpulse.domain.model.ActivityEvent
import com.devpulse.domain.model.AppSettings
import com.devpulse.domain.model.AppUpdateInfo
import com.devpulse.domain.model.AuthMethod
import com.devpulse.domain.model.CommitDiffFile
import com.devpulse.domain.model.CommitPushRequest
import com.devpulse.domain.model.CommitPushResult
import com.devpulse.domain.model.CreateRepoRequest
import com.devpulse.domain.model.DeviceCodeChallenge
import com.devpulse.domain.model.FileContentResult
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.model.Issue
import com.devpulse.domain.model.IssueComment
import com.devpulse.domain.model.NotificationItem
import com.devpulse.domain.model.PullRequest
import com.devpulse.domain.model.PullRequestMergeMethod
import com.devpulse.domain.model.PullRequestReviewEvent
import com.devpulse.domain.model.ReleaseInfo
import com.devpulse.domain.model.RepoBranch
import com.devpulse.domain.model.RepoCollaborator
import com.devpulse.domain.model.RepoCommit
import com.devpulse.domain.model.RepoContentItem
import com.devpulse.domain.model.RepoSecret
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.TokenValidationResult
import com.devpulse.domain.model.UpdateDownloadState
import com.devpulse.domain.model.UpdateRepoRequest
import com.devpulse.domain.model.WorkflowArtifact
import com.devpulse.domain.model.WorkflowDefinition
import com.devpulse.domain.model.WorkflowJob
import com.devpulse.domain.model.WorkflowRun
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun observeAccounts(): Flow<List<GitHubAccount>>
    fun observeActiveAccount(): Flow<GitHubAccount?>
    suspend fun loginWithPat(token: String, hostUrl: String = "https://api.github.com"): Result<TokenValidationResult>
    suspend fun startDeviceFlow(clientId: String): Result<DeviceCodeChallenge>
    suspend fun pollDeviceFlowToken(clientId: String, deviceCode: String): Result<TokenValidationResult?>
    suspend fun exchangeOAuthCode(clientId: String, clientSecret: String, code: String, redirectUri: String): Result<TokenValidationResult>
    suspend fun switchAccount(accountId: Long): Result<Unit>
    suspend fun removeAccount(accountId: Long): Result<Unit>
    suspend fun refreshActiveAccount(): Result<GitHubAccount>
}

interface RepoRepository {
    fun observeCachedRepositories(): Flow<List<Repository>>
    suspend fun fetchRepositories(page: Int = 1, perPage: Int = 50): Result<List<Repository>>
    suspend fun searchRepositories(query: String): Result<List<Repository>>
    suspend fun getRepository(owner: String, repo: String): Result<Repository>
    suspend fun createRepository(request: CreateRepoRequest): Result<Repository>
    suspend fun updateRepository(owner: String, repo: String, request: UpdateRepoRequest): Result<Repository>
    suspend fun deleteRepository(owner: String, repo: String): Result<Unit>
    suspend fun toggleStar(owner: String, repo: String, currentlyStarred: Boolean): Result<Boolean>
    suspend fun forkRepository(owner: String, repo: String): Result<Repository>
    suspend fun togglePinRepository(repoFullName: String): Result<Unit>
    suspend fun getReadme(owner: String, repo: String, ref: String? = null): Result<String>
    suspend fun getBranches(owner: String, repo: String): Result<List<RepoBranch>>
    suspend fun createBranch(owner: String, repo: String, newBranch: String, fromSha: String): Result<RepoBranch>
    suspend fun deleteBranch(owner: String, repo: String, branchName: String): Result<Unit>
    suspend fun getCommits(owner: String, repo: String, branch: String): Result<List<RepoCommit>>
    suspend fun getCommitDiff(owner: String, repo: String, sha: String): Result<List<CommitDiffFile>>
    suspend fun getContents(owner: String, repo: String, path: String, ref: String): Result<List<RepoContentItem>>
    suspend fun getFileContent(owner: String, repo: String, path: String, ref: String): Result<FileContentResult>
    suspend fun commitAndPush(request: CommitPushRequest): Result<CommitPushResult>
    suspend fun getCollaborators(owner: String, repo: String): Result<List<RepoCollaborator>>
    suspend fun addCollaborator(owner: String, repo: String, username: String, permission: String): Result<Unit>
    suspend fun getActionsSecrets(owner: String, repo: String): Result<List<RepoSecret>>
    suspend fun deleteActionsSecret(owner: String, repo: String, secretName: String): Result<Unit>
    suspend fun getReleases(owner: String, repo: String): Result<List<ReleaseInfo>>
    suspend fun createRelease(owner: String, repo: String, tagName: String, name: String, body: String, targetBranch: String, draft: Boolean, prerelease: Boolean): Result<ReleaseInfo>
    suspend fun getRecentActivity(username: String): Result<List<ActivityEvent>>
}

interface WorkflowRepository {
    fun observeCachedRuns(): Flow<List<WorkflowRun>>
    suspend fun getWorkflows(owner: String, repo: String): Result<List<WorkflowDefinition>>
    suspend fun getWorkflowRuns(owner: String, repo: String): Result<List<WorkflowRun>>
    suspend fun getAllRecentRuns(repos: List<Repository>): Result<List<WorkflowRun>>
    suspend fun getRunJobs(owner: String, repo: String, runId: Long): Result<List<WorkflowJob>>
    suspend fun getJobLogs(owner: String, repo: String, jobId: Long): Result<String>
    suspend fun triggerWorkflowDispatch(owner: String, repo: String, workflowId: Long, ref: String, inputs: Map<String, String>): Result<Unit>
    suspend fun rerunWorkflow(owner: String, repo: String, runId: Long, failedOnly: Boolean): Result<Unit>
    suspend fun cancelWorkflowRun(owner: String, repo: String, runId: Long): Result<Unit>
    suspend fun deleteWorkflowRunLogs(owner: String, repo: String, runId: Long): Result<Unit>
    suspend fun getRunArtifacts(owner: String, repo: String, runId: Long): Result<List<WorkflowArtifact>>
}

interface InboxRepository {
    suspend fun getPullRequests(owner: String, repo: String, state: String = "open"): Result<List<PullRequest>>
    suspend fun getMyPullRequests(login: String): Result<List<PullRequest>>
    suspend fun getPullRequestFiles(owner: String, repo: String, prNumber: Int): Result<List<CommitDiffFile>>
    suspend fun createPullRequest(owner: String, repo: String, title: String, body: String, head: String, base: String, draft: Boolean): Result<PullRequest>
    suspend fun submitPullRequestReview(owner: String, repo: String, prNumber: Int, event: PullRequestReviewEvent, body: String): Result<Unit>
    suspend fun mergePullRequest(owner: String, repo: String, prNumber: Int, method: PullRequestMergeMethod, commitTitle: String?): Result<Unit>
    suspend fun getIssues(owner: String, repo: String, state: String = "open"): Result<List<Issue>>
    suspend fun getMyIssues(login: String): Result<List<Issue>>
    suspend fun createIssue(owner: String, repo: String, title: String, body: String, labels: List<String> = emptyList()): Result<Issue>
    suspend fun updateIssueState(owner: String, repo: String, issueNumber: Int, state: String): Result<Issue>
    suspend fun getIssueComments(owner: String, repo: String, issueNumber: Int): Result<List<IssueComment>>
    suspend fun addIssueComment(owner: String, repo: String, issueNumber: Int, body: String): Result<IssueComment>
    suspend fun getNotifications(all: Boolean = false): Result<List<NotificationItem>>
    suspend fun markNotificationRead(threadId: String): Result<Unit>
}

interface UpdateRepository {
    suspend fun checkForUpdate(owner: String, repo: String, currentVersion: String): Result<AppUpdateInfo>
    fun downloadApk(downloadUrl: String, fileName: String): Flow<UpdateDownloadState>
}

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
    suspend fun clearOfflineCache()
}
