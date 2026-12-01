package com.devpulse.data.repository

import com.devpulse.data.remote.GitHubApiService
import com.devpulse.data.remote.dto.CreateCommentBodyDto
import com.devpulse.data.remote.dto.CreateIssueBodyDto
import com.devpulse.data.remote.dto.CreatePullRequestBodyDto
import com.devpulse.data.remote.dto.CreateReviewBodyDto
import com.devpulse.data.remote.dto.MergePullRequestBodyDto
import com.devpulse.data.remote.dto.UpdateIssueBodyDto
import com.devpulse.data.remote.toDomain
import com.devpulse.domain.model.CommitDiffFile
import com.devpulse.domain.model.Issue
import com.devpulse.domain.model.IssueComment
import com.devpulse.domain.model.NotificationItem
import com.devpulse.domain.model.PullRequest
import com.devpulse.domain.model.PullRequestMergeMethod
import com.devpulse.domain.model.PullRequestReviewEvent
import com.devpulse.domain.repository.InboxRepository
import javax.inject.Inject

class InboxRepositoryImpl @Inject constructor(
    private val api: GitHubApiService
) : InboxRepository {

    override suspend fun getPullRequests(owner: String, repo: String, state: String): Result<List<PullRequest>> = runCatching {
        api.getPullRequests(owner, repo, state).map { it.toDomain("$owner/$repo") }
    }

    override suspend fun getMyPullRequests(login: String): Result<List<PullRequest>> = runCatching {
        val items = api.searchIssues("is:pr involves:$login is:open").items
        items.map { issue ->
            val repoFull = issue.repositoryUrl.substringAfter("/repos/", "")
            PullRequest(
                id = issue.id,
                number = issue.number,
                title = issue.title,
                body = issue.body ?: "",
                state = issue.state,
                isDraft = false,
                isMerged = false,
                authorLogin = issue.user?.login ?: login,
                authorAvatarUrl = issue.user?.avatarUrl,
                headBranch = "",
                baseBranch = "",
                repoFullName = repoFull,
                updatedAt = issue.updatedAt,
                htmlUrl = issue.htmlUrl
            )
        }
    }

    override suspend fun getPullRequestFiles(owner: String, repo: String, prNumber: Int): Result<List<CommitDiffFile>> = runCatching {
        api.getPullRequestFiles(owner, repo, prNumber).map { it.toDomain() }
    }

    override suspend fun createPullRequest(
        owner: String,
        repo: String,
        title: String,
        body: String,
        head: String,
        base: String,
        draft: Boolean
    ): Result<PullRequest> = runCatching {
        api.createPullRequest(
            owner,
            repo,
            CreatePullRequestBodyDto(title = title.trim(), body = body.trim(), head = head, base = base, draft = draft)
        ).toDomain("$owner/$repo")
    }

    override suspend fun submitPullRequestReview(
        owner: String,
        repo: String,
        prNumber: Int,
        event: PullRequestReviewEvent,
        body: String
    ): Result<Unit> = runCatching {
        val resp = api.submitPullRequestReview(
            owner,
            repo,
            prNumber,
            CreateReviewBodyDto(event = event.apiValue, body = body.trim())
        )
        if (!resp.isSuccessful) throw IllegalStateException("Review failed (${resp.code()}): ${resp.message()}")
    }

    override suspend fun mergePullRequest(
        owner: String,
        repo: String,
        prNumber: Int,
        method: PullRequestMergeMethod,
        commitTitle: String?
    ): Result<Unit> = runCatching {
        val resp = api.mergePullRequest(
            owner,
            repo,
            prNumber,
            MergePullRequestBodyDto(mergeMethod = method.apiValue, commitTitle = commitTitle?.takeIf { it.isNotBlank() })
        )
        if (!resp.isSuccessful) throw IllegalStateException("Merge failed (${resp.code()}): ${resp.message()}")
    }

    override suspend fun getIssues(owner: String, repo: String, state: String): Result<List<Issue>> = runCatching {
        api.getIssues(owner, repo, state).map { it.toDomain("$owner/$repo") }
    }

    override suspend fun getMyIssues(login: String): Result<List<Issue>> = runCatching {
        api.searchIssues("is:issue involves:$login is:open").items.map { it.toDomain() }
    }

    override suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String,
        labels: List<String>
    ): Result<Issue> = runCatching {
        api.createIssue(
            owner,
            repo,
            CreateIssueBodyDto(title = title.trim(), body = body.trim(), labels = labels)
        ).toDomain("$owner/$repo")
    }

    override suspend fun updateIssueState(
        owner: String,
        repo: String,
        issueNumber: Int,
        state: String
    ): Result<Issue> = runCatching {
        api.updateIssue(owner, repo, issueNumber, UpdateIssueBodyDto(state)).toDomain("$owner/$repo")
    }

    override suspend fun getIssueComments(owner: String, repo: String, issueNumber: Int): Result<List<IssueComment>> = runCatching {
        api.getIssueComments(owner, repo, issueNumber).map { it.toDomain() }
    }

    override suspend fun addIssueComment(
        owner: String,
        repo: String,
        issueNumber: Int,
        body: String
    ): Result<IssueComment> = runCatching {
        api.addIssueComment(owner, repo, issueNumber, CreateCommentBodyDto(body.trim())).toDomain()
    }

    override suspend fun getNotifications(all: Boolean): Result<List<NotificationItem>> = runCatching {
        api.getNotifications(all).map { it.toDomain() }
    }

    override suspend fun markNotificationRead(threadId: String): Result<Unit> = runCatching {
        val resp = api.markThreadRead(threadId)
        if (!resp.isSuccessful) throw IllegalStateException("Failed to mark read (${resp.code()})")
    }
}
