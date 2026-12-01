package com.devpulse.data.repository

import com.devpulse.data.remote.GitHubApiService
import com.devpulse.data.remote.SealedBoxEncryptor
import com.devpulse.data.remote.dto.CreateGistBodyDto
import com.devpulse.data.remote.dto.CreateGistFileBodyDto
import com.devpulse.data.remote.dto.GistDto
import com.devpulse.data.remote.dto.PutSecretBodyDto
import com.devpulse.data.remote.dto.UpdateGistBodyDto
import com.devpulse.data.remote.dto.UpdatePullRequestBodyDto
import com.devpulse.data.remote.toDomain
import com.devpulse.domain.model.BranchComparison
import com.devpulse.domain.model.CodeSearchItem
import com.devpulse.domain.model.DependabotAlertSummary
import com.devpulse.domain.model.GistFile
import com.devpulse.domain.model.GistInfo
import com.devpulse.domain.model.GitHubPagesInfo
import com.devpulse.domain.model.GitHubUserSearchItem
import com.devpulse.domain.model.PullRequest
import com.devpulse.domain.model.RepoTag
import com.devpulse.domain.repository.DeveloperToolsRepository
import retrofit2.HttpException
import javax.inject.Inject

class DeveloperToolsRepositoryImpl @Inject constructor(
    private val api: GitHubApiService
) : DeveloperToolsRepository {

    override suspend fun isWatching(owner: String, repo: String): Result<Boolean> = runCatching {
        val resp = api.checkWatching(owner, repo)
        resp.isSuccessful
    }

    override suspend fun toggleWatch(owner: String, repo: String, currentlyWatching: Boolean): Result<Boolean> = runCatching {
        if (currentlyWatching) {
            val resp = api.unwatchRepository(owner, repo)
            if (!resp.isSuccessful && resp.code() != 404) {
                throw IllegalStateException("Failed to unwatch (${resp.code()})")
            }
            false
        } else {
            val resp = api.watchRepository(owner, repo, subscribed = true)
            if (!resp.isSuccessful) {
                throw IllegalStateException("Failed to watch (${resp.code()})")
            }
            true
        }
    }

    override suspend fun removeCollaborator(owner: String, repo: String, username: String): Result<Unit> = runCatching {
        val resp = api.removeCollaborator(owner, repo, username)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Failed to remove collaborator (${resp.code()})")
        }
    }

    override suspend fun getTags(owner: String, repo: String): Result<List<RepoTag>> = runCatching {
        api.getTags(owner, repo).map {
            RepoTag(name = it.name, commitSha = it.commit.sha, zipballUrl = it.zipballUrl)
        }
    }

    override suspend fun compareBranches(owner: String, repo: String, base: String, head: String): Result<BranchComparison> = runCatching {
        val res = api.compareCommits(owner, repo, "$base...$head")
        BranchComparison(
            status = res.status,
            aheadBy = res.aheadBy,
            behindBy = res.behindBy,
            totalCommits = res.totalCommits,
            commits = res.commits.map { it.toDomain() },
            files = res.files.map { it.toDomain() }
        )
    }

    override suspend fun updatePullRequestState(owner: String, repo: String, prNumber: Int, state: String): Result<PullRequest> = runCatching {
        api.updatePullRequest(owner, repo, prNumber, UpdatePullRequestBodyDto(state = state)).toDomain("$owner/$repo")
    }

    override suspend fun deleteRelease(owner: String, repo: String, releaseId: Long): Result<Unit> = runCatching {
        val resp = api.deleteRelease(owner, repo, releaseId)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Failed to delete release (${resp.code()})")
        }
    }

    override suspend fun putActionsSecret(owner: String, repo: String, secretName: String, plainValue: String): Result<Unit> = runCatching {
        val cleanName = secretName.trim().uppercase()
        require(cleanName.isNotBlank()) { "Secret name cannot be empty" }
        require(plainValue.isNotBlank()) { "Secret value cannot be empty" }
        val pubKey = api.getActionsPublicKey(owner, repo)
        val encrypted = SealedBoxEncryptor.sealToBase64(plainValue, pubKey.key)
        val resp = api.putActionsSecret(
            owner = owner,
            repo = repo,
            secretName = cleanName,
            body = PutSecretBodyDto(encryptedValue = encrypted, keyId = pubKey.keyId)
        )
        if (!resp.isSuccessful) {
            throw IllegalStateException("Failed to save secret (${resp.code()})")
        }
    }

    override suspend fun setWorkflowEnabled(owner: String, repo: String, workflowId: Long, enabled: Boolean): Result<Unit> = runCatching {
        val resp = if (enabled) api.enableWorkflow(owner, repo, workflowId) else api.disableWorkflow(owner, repo, workflowId)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Failed to ${if (enabled) "enable" else "disable"} workflow (${resp.code()})")
        }
    }

    override suspend fun getDependabotAlerts(owner: String, repo: String): Result<List<DependabotAlertSummary>> = runCatching {
        try {
            api.getDependabotAlerts(owner, repo).map {
                DependabotAlertSummary(
                    number = it.number,
                    state = it.state,
                    severity = it.advisory.severity,
                    packageName = it.vulnerability.pkg.name,
                    summary = it.advisory.summary,
                    htmlUrl = it.htmlUrl
                )
            }
        } catch (e: HttpException) {
            if (e.code() == 403 || e.code() == 404) {
                throw IllegalStateException("Dependabot alerts are disabled or require security_events permission.")
            }
            throw e
        }
    }

    override suspend fun getGitHubPages(owner: String, repo: String): Result<GitHubPagesInfo?> = runCatching {
        try {
            val dto = api.getGitHubPages(owner, repo)
            GitHubPagesInfo(
                url = dto.htmlUrl,
                status = dto.status,
                branch = dto.source?.branch,
                path = dto.source?.path
            )
        } catch (e: HttpException) {
            if (e.code() == 404) null else throw e
        }
    }

    override suspend fun getGists(page: Int): Result<List<GistInfo>> = runCatching {
        api.getGists(page = page).map { it.toDomain() }
    }

    override suspend fun getGist(gistId: String): Result<GistInfo> = runCatching {
        api.getGist(gistId).toDomain()
    }

    override suspend fun createGist(description: String, isPublic: Boolean, filename: String, content: String): Result<GistInfo> = runCatching {
        require(filename.isNotBlank()) { "Filename is required" }
        api.createGist(
            CreateGistBodyDto(
                description = description.trim(),
                public = isPublic,
                files = mapOf(filename.trim() to CreateGistFileBodyDto(content))
            )
        ).toDomain()
    }

    override suspend fun updateGist(gistId: String, description: String?, filename: String, content: String): Result<GistInfo> = runCatching {
        api.updateGist(
            gistId,
            UpdateGistBodyDto(
                description = description,
                files = mapOf(filename.trim() to CreateGistFileBodyDto(content))
            )
        ).toDomain()
    }

    override suspend fun deleteGist(gistId: String): Result<Unit> = runCatching {
        val resp = api.deleteGist(gistId)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Failed to delete gist (${resp.code()})")
        }
    }

    override suspend fun searchUsers(query: String): Result<List<GitHubUserSearchItem>> = runCatching {
        if (query.isBlank()) return@runCatching emptyList()
        api.searchUsers(query.trim()).items.map {
            GitHubUserSearchItem(
                id = it.id,
                login = it.login,
                avatarUrl = it.avatarUrl,
                htmlUrl = it.htmlUrl,
                type = it.type
            )
        }
    }

    override suspend fun searchCode(query: String): Result<List<CodeSearchItem>> = runCatching {
        if (query.isBlank()) return@runCatching emptyList()
        api.searchCode(query.trim()).items.map {
            CodeSearchItem(
                name = it.name,
                path = it.path,
                repoFullName = it.repository.fullName,
                htmlUrl = it.htmlUrl
            )
        }
    }

    private fun GistDto.toDomain(): GistInfo = GistInfo(
        id = id,
        description = description.orEmpty(),
        isPublic = public,
        htmlUrl = htmlUrl,
        updatedAt = updatedAt,
        files = files.values.map { f ->
            GistFile(
                filename = f.filename,
                language = f.language,
                sizeBytes = f.size,
                content = f.content.orEmpty(),
                rawUrl = f.rawUrl
            )
        }
    )
}
