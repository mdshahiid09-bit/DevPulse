package com.devpulse.domain.model

data class GistFile(
    val filename: String,
    val language: String?,
    val sizeBytes: Int,
    val content: String,
    val rawUrl: String?
)

data class GistInfo(
    val id: String,
    val description: String,
    val isPublic: Boolean,
    val htmlUrl: String,
    val updatedAt: String,
    val files: List<GistFile>
)

data class RepoTag(
    val name: String,
    val commitSha: String,
    val zipballUrl: String
)

data class BranchComparison(
    val status: String,
    val aheadBy: Int,
    val behindBy: Int,
    val totalCommits: Int,
    val commits: List<RepoCommit>,
    val files: List<CommitDiffFile>
)

data class GitHubUserSearchItem(
    val id: Long,
    val login: String,
    val avatarUrl: String?,
    val htmlUrl: String,
    val type: String
)

data class CodeSearchItem(
    val name: String,
    val path: String,
    val repoFullName: String,
    val htmlUrl: String
)

data class DependabotAlertSummary(
    val number: Int,
    val state: String,
    val severity: String,
    val packageName: String,
    val summary: String,
    val htmlUrl: String
)

data class GitHubPagesInfo(
    val url: String?,
    val status: String?,
    val branch: String?,
    val path: String?
)
