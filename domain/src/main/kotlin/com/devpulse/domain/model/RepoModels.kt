package com.devpulse.domain.model

enum class RepoVisibility {
    PUBLIC,
    PRIVATE
}

enum class RepoFilter {
    ALL,
    OWNER,
    PUBLIC,
    PRIVATE,
    STARRED,
    FORKS
}

enum class RepoSort {
    UPDATED,
    STARS,
    NAME
}

data class Repository(
    val id: Long,
    val name: String,
    val fullName: String,
    val ownerLogin: String,
    val ownerAvatarUrl: String?,
    val description: String?,
    val visibility: RepoVisibility,
    val isPrivate: Boolean,
    val isFork: Boolean,
    val isArchived: Boolean,
    val defaultBranch: String,
    val language: String?,
    val starsCount: Int,
    val forksCount: Int,
    val openIssuesCount: Int,
    val watchersCount: Int,
    val htmlUrl: String,
    val cloneUrl: String,
    val topics: List<String> = emptyList(),
    val updatedAt: String,
    val isStarred: Boolean = false,
    val isPinned: Boolean = false
)

data class CreateRepoRequest(
    val name: String,
    val description: String,
    val visibility: RepoVisibility,
    val autoInit: Boolean = true,
    val gitignoreTemplate: String? = null,
    val licenseTemplate: String? = null
)

data class UpdateRepoRequest(
    val name: String? = null,
    val description: String? = null,
    val visibility: RepoVisibility? = null,
    val defaultBranch: String? = null,
    val archived: Boolean? = null,
    val topics: List<String>? = null
)

data class RepoBranch(
    val name: String,
    val commitSha: String,
    val isProtected: Boolean
)

data class RepoCommit(
    val sha: String,
    val message: String,
    val authorName: String,
    val authorAvatarUrl: String?,
    val date: String,
    val additions: Int = 0,
    val deletions: Int = 0
)

data class CommitDiffFile(
    val filename: String,
    val status: String,
    val additions: Int,
    val deletions: Int,
    val patch: String?
)

data class RepoContentItem(
    val name: String,
    val path: String,
    val type: ContentType,
    val size: Long,
    val sha: String,
    val downloadUrl: String? = null
) {
    enum class ContentType { FILE, DIR, SYMLINK, SUBMODULE }
}

data class FileContentResult(
    val path: String,
    val sha: String,
    val content: String,
    val size: Long,
    val isBinary: Boolean = false
)

data class FileEditChange(
    val path: String,
    val content: String,
    val delete: Boolean = false
)

data class CommitPushRequest(
    val owner: String,
    val repo: String,
    val branch: String,
    val newBranchName: String? = null,
    val commitMessage: String,
    val commitDescription: String = "",
    val changes: List<FileEditChange>,
    val createPullRequest: Boolean = false,
    val prTitle: String? = null
)

data class CommitPushResult(
    val commitSha: String,
    val branch: String,
    val pullRequestNumber: Int? = null,
    val pullRequestUrl: String? = null
)

data class RepoCollaborator(
    val login: String,
    val avatarUrl: String?,
    val permission: String
)

data class RepoSecret(
    val name: String,
    val updatedAt: String
)

data class ReleaseAsset(
    val id: Long,
    val name: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val contentType: String
)

data class ReleaseInfo(
    val id: Long,
    val tagName: String,
    val name: String,
    val body: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean,
    val publishedAt: String,
    val htmlUrl: String,
    val assets: List<ReleaseAsset> = emptyList()
)
