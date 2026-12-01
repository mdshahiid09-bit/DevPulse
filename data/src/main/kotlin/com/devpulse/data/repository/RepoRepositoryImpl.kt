package com.devpulse.data.repository

import android.util.Base64
import com.devpulse.data.local.PinnedRepoEntity
import com.devpulse.data.local.RepoDao
import com.devpulse.data.remote.GitHubApiService
import com.devpulse.data.remote.dto.AddCollaboratorBodyDto
import com.devpulse.data.remote.dto.CreateBlobBodyDto
import com.devpulse.data.remote.dto.CreateGitCommitBodyDto
import com.devpulse.data.remote.dto.CreatePullRequestBodyDto
import com.devpulse.data.remote.dto.CreateRefBodyDto
import com.devpulse.data.remote.dto.CreateReleaseBodyDto
import com.devpulse.data.remote.dto.CreateRepoBodyDto
import com.devpulse.data.remote.dto.CreateTreeBodyDto
import com.devpulse.data.remote.dto.CreateTreeEntryDto
import com.devpulse.data.remote.dto.UpdateRefBodyDto
import com.devpulse.data.remote.dto.UpdateRepoBodyDto
import com.devpulse.data.remote.dto.UpdateTopicsBodyDto
import com.devpulse.data.remote.toDomain
import com.devpulse.data.remote.toEntity
import com.devpulse.domain.model.ActivityEvent
import com.devpulse.domain.model.CommitDiffFile
import com.devpulse.domain.model.CommitPushRequest
import com.devpulse.domain.model.CommitPushResult
import com.devpulse.domain.model.CreateRepoRequest
import com.devpulse.domain.model.FileContentResult
import com.devpulse.domain.model.ReleaseInfo
import com.devpulse.domain.model.RepoBranch
import com.devpulse.domain.model.RepoCollaborator
import com.devpulse.domain.model.RepoCommit
import com.devpulse.domain.model.RepoContentItem
import com.devpulse.domain.model.RepoSecret
import com.devpulse.domain.model.RepoVisibility
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.UpdateRepoRequest
import com.devpulse.domain.repository.RepoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

class RepoRepositoryImpl @Inject constructor(
    private val api: GitHubApiService,
    private val repoDao: RepoDao
) : RepoRepository {

    override fun observeCachedRepositories(): Flow<List<Repository>> =
        combine(repoDao.observeRepos(), repoDao.observePinned()) { repos, pinned ->
            val pinnedSet = pinned.toSet()
            repos.map { it.toDomain(pinnedSet) }
        }

    override suspend fun fetchRepositories(page: Int, perPage: Int): Result<List<Repository>> = runCatching {
        val pinnedSet = repoDao.observePinned().first().toSet()
        val remote = api.getUserRepos(page = page, perPage = perPage)
        val domain = remote.map { it.toDomain(isPinned = it.fullName in pinnedSet) }
        if (page == 1) {
            repoDao.insertRepos(domain.map { it.toEntity() })
        }
        domain
    }

    override suspend fun searchRepositories(query: String): Result<List<Repository>> = runCatching {
        val pinnedSet = repoDao.observePinned().first().toSet()
        api.searchRepositories(query).items.map { it.toDomain(isPinned = it.fullName in pinnedSet) }
    }

    override suspend fun getRepository(owner: String, repo: String): Result<Repository> = runCatching {
        val dto = api.getRepository(owner, repo)
        val isPinned = repoDao.isPinned(dto.fullName)
        val isStarred = runCatching { api.checkIfStarred(owner, repo).code() == 204 }.getOrDefault(false)
        val domain = dto.toDomain(isPinned = isPinned, isStarred = isStarred)
        repoDao.insertRepos(listOf(domain.toEntity()))
        domain
    }

    override suspend fun createRepository(request: CreateRepoRequest): Result<Repository> = runCatching {
        val dto = api.createRepository(
            CreateRepoBodyDto(
                name = request.name.trim(),
                description = request.description.trim(),
                private = request.visibility == RepoVisibility.PRIVATE,
                autoInit = request.autoInit,
                gitignoreTemplate = request.gitignoreTemplate?.takeIf { it.isNotBlank() },
                licenseTemplate = request.licenseTemplate?.takeIf { it.isNotBlank() }
            )
        )
        val domain = dto.toDomain()
        repoDao.insertRepos(listOf(domain.toEntity()))
        domain
    }

    override suspend fun updateRepository(
        owner: String,
        repo: String,
        request: UpdateRepoRequest
    ): Result<Repository> = runCatching {
        val updatedDto = api.updateRepository(
            owner = owner,
            repo = repo,
            body = UpdateRepoBodyDto(
                name = request.name?.trim(),
                description = request.description?.trim(),
                private = request.visibility?.let { it == RepoVisibility.PRIVATE },
                visibility = request.visibility?.let {
                    if (it == RepoVisibility.PRIVATE) "private" else "public"
                },
                defaultBranch = request.defaultBranch,
                archived = request.archived
            )
        )
        val finalRepoName = updatedDto.name
        request.topics?.let { topics ->
            api.replaceTopics(owner, finalRepoName, UpdateTopicsBodyDto(topics))
        }
        val isPinned = repoDao.isPinned(updatedDto.fullName)
        val domain = updatedDto.toDomain(isPinned = isPinned)
        repoDao.insertRepos(listOf(domain.toEntity()))
        domain
    }

    override suspend fun deleteRepository(owner: String, repo: String): Result<Unit> = runCatching {
        val resp = api.deleteRepository(owner, repo)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Delete repo failed (${resp.code()}): ${resp.message()}")
        }
        repoDao.deleteRepo("$owner/$repo")
    }

    override suspend fun toggleStar(owner: String, repo: String, currentlyStarred: Boolean): Result<Boolean> = runCatching {
        val resp = if (currentlyStarred) api.unstarRepository(owner, repo) else api.starRepository(owner, repo)
        if (!resp.isSuccessful) throw IllegalStateException("Star update failed (${resp.code()})")
        !currentlyStarred
    }

    override suspend fun forkRepository(owner: String, repo: String): Result<Repository> = runCatching {
        val forked = api.forkRepository(owner, repo).toDomain()
        repoDao.insertRepos(listOf(forked.toEntity()))
        forked
    }

    override suspend fun togglePinRepository(repoFullName: String): Result<Unit> = runCatching {
        if (repoDao.isPinned(repoFullName)) {
            repoDao.unpinRepo(repoFullName)
        } else {
            repoDao.pinRepo(PinnedRepoEntity(repoFullName))
        }
    }

    override suspend fun getReadme(owner: String, repo: String, ref: String?): Result<String> = runCatching {
        val resp = api.getReadmeRaw(owner, repo, ref)
        if (!resp.isSuccessful) {
            if (resp.code() == 404) return@runCatching "No README found in this repository."
            throw IllegalStateException("Failed to load README (${resp.code()})")
        }
        resp.body()?.string() ?: ""
    }

    override suspend fun getBranches(owner: String, repo: String): Result<List<RepoBranch>> = runCatching {
        api.getBranches(owner, repo).map { it.toDomain() }
    }

    override suspend fun createBranch(
        owner: String,
        repo: String,
        newBranch: String,
        fromSha: String
    ): Result<RepoBranch> = runCatching {
        val ref = api.createRef(owner, repo, CreateRefBodyDto("refs/heads/${newBranch.trim()}", fromSha))
        RepoBranch(name = newBranch.trim(), commitSha = ref.obj.sha, isProtected = false)
    }

    override suspend fun deleteBranch(owner: String, repo: String, branchName: String): Result<Unit> = runCatching {
        val resp = api.deleteBranchRef(owner, repo, branchName)
        if (!resp.isSuccessful) throw IllegalStateException("Delete branch failed (${resp.code()})")
    }

    override suspend fun getCommits(owner: String, repo: String, branch: String): Result<List<RepoCommit>> = runCatching {
        api.getCommits(owner, repo, branch).map { it.toDomain() }
    }

    override suspend fun getCommitDiff(owner: String, repo: String, sha: String): Result<List<CommitDiffFile>> = runCatching {
        api.getCommitDetail(owner, repo, sha).files.map { it.toDomain() }
    }

    override suspend fun getContents(
        owner: String,
        repo: String,
        path: String,
        ref: String
    ): Result<List<RepoContentItem>> = runCatching {
        api.getDirectoryContents(owner, repo, path.trimStart('/'), ref)
            .map { it.toDomain() }
            .sortedWith(compareBy<RepoContentItem> { it.type != RepoContentItem.ContentType.DIR }.thenBy { it.name.lowercase() })
    }

    override suspend fun getFileContent(
        owner: String,
        repo: String,
        path: String,
        ref: String
    ): Result<FileContentResult> = runCatching {
        val dto = api.getFileContent(owner, repo, path.trimStart('/'), ref)
        val rawBase64 = dto.content?.replace("\n", "") ?: ""
        val decodedBytes = if (rawBase64.isNotEmpty()) {
            Base64.decode(rawBase64, Base64.DEFAULT)
        } else {
            ByteArray(0)
        }
        val isBinary = decodedBytes.take(512).any { it == 0.toByte() }
        val text = if (isBinary) "" else String(decodedBytes, Charsets.UTF_8)
        FileContentResult(
            path = dto.path,
            sha = dto.sha,
            content = text,
            size = dto.size,
            isBinary = isBinary
        )
    }

    override suspend fun commitAndPush(request: CommitPushRequest): Result<CommitPushResult> = runCatching {
        require(request.commitMessage.isNotBlank()) { "Commit message is required" }
        require(request.changes.isNotEmpty()) { "No changes to commit" }

        val requestedNewBranch = request.newBranchName?.trim()?.takeIf { it.isNotEmpty() }
        val targetBranch = if (requestedNewBranch != null) {
            val baseRef = api.getBranchRef(request.owner, request.repo, request.branch)
            api.createRef(
                request.owner,
                request.repo,
                CreateRefBodyDto(
                    ref = "refs/heads/$requestedNewBranch",
                    sha = baseRef.obj.sha
                )
            )
            requestedNewBranch
        } else {
            request.branch
        }

        val ref = api.getBranchRef(request.owner, request.repo, targetBranch)
        val latestCommitSha = ref.obj.sha
        val latestCommit = api.getGitCommit(request.owner, request.repo, latestCommitSha)

        val treeEntries = request.changes.map { change ->
            if (change.delete) {
                CreateTreeEntryDto(path = change.path.trimStart('/'), sha = JsonNull)
            } else {
                val blob = api.createBlob(
                    request.owner,
                    request.repo,
                    CreateBlobBodyDto(content = change.content, encoding = "utf-8")
                )
                CreateTreeEntryDto(path = change.path.trimStart('/'), sha = JsonPrimitive(blob.sha))
            }
        }

        val newTree = api.createTree(
            request.owner,
            request.repo,
            CreateTreeBodyDto(baseTree = latestCommit.tree.sha, tree = treeEntries)
        )

        val fullMessage = if (request.commitDescription.isBlank()) {
            request.commitMessage.trim()
        } else {
            "${request.commitMessage.trim()}\n\n${request.commitDescription.trim()}"
        }

        val createdCommit = api.createGitCommit(
            request.owner,
            request.repo,
            CreateGitCommitBodyDto(
                message = fullMessage,
                tree = newTree.sha,
                parents = listOf(latestCommitSha)
            )
        )

        api.updateBranchRef(
            request.owner,
            request.repo,
            targetBranch,
            UpdateRefBodyDto(sha = createdCommit.sha)
        )

        var prNumber: Int? = null
        var prUrl: String? = null
        if (request.createPullRequest && targetBranch != request.branch) {
            val pr = api.createPullRequest(
                request.owner,
                request.repo,
                CreatePullRequestBodyDto(
                    title = request.prTitle?.takeIf { it.isNotBlank() } ?: request.commitMessage.trim(),
                    body = request.commitDescription.trim(),
                    head = targetBranch,
                    base = request.branch
                )
            )
            prNumber = pr.number
            prUrl = pr.htmlUrl
        }

        CommitPushResult(
            commitSha = createdCommit.sha,
            branch = targetBranch,
            pullRequestNumber = prNumber,
            pullRequestUrl = prUrl
        )
    }

    override suspend fun getCollaborators(owner: String, repo: String): Result<List<RepoCollaborator>> = runCatching {
        api.getCollaborators(owner, repo).map { it.toDomain() }
    }

    override suspend fun addCollaborator(
        owner: String,
        repo: String,
        username: String,
        permission: String
    ): Result<Unit> = runCatching {
        val resp = api.addCollaborator(owner, repo, username.trim(), AddCollaboratorBodyDto(permission))
        if (!resp.isSuccessful) throw IllegalStateException("Failed to add collaborator (${resp.code()})")
    }

    override suspend fun getActionsSecrets(owner: String, repo: String): Result<List<RepoSecret>> = runCatching {
        api.getActionsSecrets(owner, repo).secrets.map { it.toDomain() }
    }

    override suspend fun deleteActionsSecret(owner: String, repo: String, secretName: String): Result<Unit> = runCatching {
        val resp = api.deleteActionsSecret(owner, repo, secretName)
        if (!resp.isSuccessful) throw IllegalStateException("Failed to delete secret (${resp.code()})")
    }

    override suspend fun getReleases(owner: String, repo: String): Result<List<ReleaseInfo>> = runCatching {
        api.getReleases(owner, repo).map { it.toDomain() }
    }

    override suspend fun createRelease(
        owner: String,
        repo: String,
        tagName: String,
        name: String,
        body: String,
        targetBranch: String,
        draft: Boolean,
        prerelease: Boolean
    ): Result<ReleaseInfo> = runCatching {
        api.createRelease(
            owner,
            repo,
            CreateReleaseBodyDto(
                tagName = tagName.trim(),
                targetCommitish = targetBranch,
                name = name.trim().ifBlank { tagName.trim() },
                body = body.trim(),
                draft = draft,
                prerelease = prerelease
            )
        ).toDomain()
    }

    override suspend fun getRecentActivity(username: String): Result<List<ActivityEvent>> = runCatching {
        api.getReceivedEvents(username).map { it.toDomain() }
    }
}
