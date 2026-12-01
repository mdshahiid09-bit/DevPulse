package com.devpulse.domain.repository

import com.devpulse.domain.model.ActivityEvent
import com.devpulse.domain.model.AppSettings
import com.devpulse.domain.model.AppUpdateInfo
import com.devpulse.domain.model.AuthMethod
import com.devpulse.domain.model.BranchComparison
import com.devpulse.domain.model.CodeSearchItem
import com.devpulse.domain.model.CommitDiffFile
import com.devpulse.domain.model.CommitPushRequest
import com.devpulse.domain.model.CommitPushResult
import com.devpulse.domain.model.CreateRepoRequest
import com.devpulse.domain.model.DependabotAlertSummary
import com.devpulse.domain.model.DeviceCodeChallenge
import com.devpulse.domain.model.DeviceFlowPollResult
import com.devpulse.domain.model.DownloadItem
import com.devpulse.domain.model.FileContentResult
import com.devpulse.domain.model.InAppDownloadState
import com.devpulse.domain.model.GistInfo
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.model.GitHubPagesInfo
import com.devpulse.domain.model.GitHubUserSearchItem
import com.devpulse.domain.model.GitOperationProgress
import com.devpulse.domain.model.GitStatusSummary
import com.devpulse.domain.model.Issue
import com.devpulse.domain.model.IssueComment
import com.devpulse.domain.model.LocalFileEntry
import com.devpulse.domain.model.LocalGitCommit
import com.devpulse.domain.model.LocalGitWorkspace
import com.devpulse.domain.model.NotificationItem
import com.devpulse.domain.model.PullRequest
import com.devpulse.domain.model.PullRequestMergeMethod
import com.devpulse.domain.model.PullRequestReviewEvent
import com.devpulse.domain.model.RateLimitInfo
import com.devpulse.domain.model.ReleaseInfo
import com.devpulse.domain.model.RepoBranch
import com.devpulse.domain.model.RepoCollaborator
import com.devpulse.domain.model.RepoCommit
import com.devpulse.domain.model.RepoContentItem
import com.devpulse.domain.model.RepoSecret
import com.devpulse.domain.model.RepoTag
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
    suspend fun pollDeviceFlowToken(clientId: String, deviceCode: String): Result<DeviceFlowPollResult>
    suspend fun exchangeOAuthCode(clientId: String, code: String, redirectUri: String, codeVerifier: String): Result<TokenValidationResult>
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
    fun observeRateLimit(): Flow<RateLimitInfo>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
    suspend fun setPin(pin: String?)
    suspend fun verifyPin(pin: String): Boolean
    suspend fun clearOfflineCache()
    suspend fun wipeAllData()
}

interface DeveloperToolsRepository {
    suspend fun isWatching(owner: String, repo: String): Result<Boolean>
    suspend fun toggleWatch(owner: String, repo: String, currentlyWatching: Boolean): Result<Boolean>
    suspend fun removeCollaborator(owner: String, repo: String, username: String): Result<Unit>
    suspend fun getTags(owner: String, repo: String): Result<List<RepoTag>>
    suspend fun compareBranches(owner: String, repo: String, base: String, head: String): Result<BranchComparison>
    suspend fun updatePullRequestState(owner: String, repo: String, prNumber: Int, state: String): Result<PullRequest>
    suspend fun deleteRelease(owner: String, repo: String, releaseId: Long): Result<Unit>
    suspend fun putActionsSecret(owner: String, repo: String, secretName: String, plainValue: String): Result<Unit>
    suspend fun setWorkflowEnabled(owner: String, repo: String, workflowId: Long, enabled: Boolean): Result<Unit>
    suspend fun getDependabotAlerts(owner: String, repo: String): Result<List<DependabotAlertSummary>>
    suspend fun getGitHubPages(owner: String, repo: String): Result<GitHubPagesInfo?>
    suspend fun getGists(page: Int = 1): Result<List<GistInfo>>
    suspend fun getGist(gistId: String): Result<GistInfo>
    suspend fun createGist(description: String, isPublic: Boolean, filename: String, content: String): Result<GistInfo>
    suspend fun updateGist(gistId: String, description: String?, filename: String, content: String): Result<GistInfo>
    suspend fun deleteGist(gistId: String): Result<Unit>
    suspend fun searchUsers(query: String): Result<List<GitHubUserSearchItem>>
    suspend fun searchCode(query: String): Result<List<CodeSearchItem>>
}

interface LocalGitRepository {
    suspend fun listWorkspaces(): List<LocalGitWorkspace>
    fun cloneRepository(owner: String, repo: String, cloneUrl: String, branch: String? = null): Flow<GitOperationProgress>
    suspend fun initRepository(name: String): Result<LocalGitWorkspace>
    suspend fun deleteWorkspace(workspacePath: String): Result<Unit>
    suspend fun getStatus(workspacePath: String): Result<GitStatusSummary>
    suspend fun stageFile(workspacePath: String, relativePath: String): Result<Unit>
    suspend fun stageAll(workspacePath: String): Result<Unit>
    suspend fun unstageFile(workspacePath: String, relativePath: String): Result<Unit>
    suspend fun commit(workspacePath: String, message: String, authorName: String, authorEmail: String): Result<String>
    suspend fun fetch(workspacePath: String): Result<String>
    suspend fun pull(workspacePath: String): Result<String>
    suspend fun push(workspacePath: String): Result<String>
    suspend fun getBranches(workspacePath: String): Result<List<String>>
    suspend fun createBranch(workspacePath: String, branchName: String, checkout: Boolean = true): Result<Unit>
    suspend fun checkoutBranch(workspacePath: String, branchName: String): Result<Unit>
    suspend fun deleteBranch(workspacePath: String, branchName: String): Result<Unit>
    suspend fun mergeBranch(workspacePath: String, branchName: String): Result<String>
    suspend fun resolveConflict(workspacePath: String, relativePath: String, useOurs: Boolean): Result<Unit>
    suspend fun getLog(workspacePath: String, maxCount: Int = 30): Result<List<LocalGitCommit>>
    suspend fun getWorkingDiff(workspacePath: String): Result<String>
    suspend fun listFiles(workspacePath: String, relativePath: String = ""): Result<List<LocalFileEntry>>
    suspend fun readFile(workspacePath: String, relativePath: String): Result<String>
    suspend fun writeFile(workspacePath: String, relativePath: String, content: String): Result<Unit>
    suspend fun createFileOrDir(workspacePath: String, relativePath: String, isDir: Boolean): Result<Unit>
    suspend fun renameFile(workspacePath: String, oldRelativePath: String, newRelativePath: String): Result<Unit>
    suspend fun deleteFile(workspacePath: String, relativePath: String): Result<Unit>
}

interface DownloadRepository {
    fun downloadFile(
        url: String,
        fileName: String,
        mimeType: String? = null,
        useAuthHeader: Boolean = true
    ): Flow<InAppDownloadState>
    suspend fun listDownloads(): List<DownloadItem>
    suspend fun deleteDownload(localPath: String): Result<Unit>
    suspend fun exportToPublicDownloads(localPath: String, fileName: String, mimeType: String): Result<String>
}
