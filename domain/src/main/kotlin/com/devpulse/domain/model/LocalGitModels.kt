package com.devpulse.domain.model

data class LocalGitWorkspace(
    val id: String,
    val name: String,
    val owner: String?,
    val repoName: String?,
    val path: String,
    val currentBranch: String,
    val changedFilesCount: Int,
    val sizeBytes: Long
)

data class GitStatusSummary(
    val branch: String,
    val staged: List<String>,
    val modified: List<String>,
    val untracked: List<String>,
    val conflicting: List<String>
) {
    val hasChanges: Boolean
        get() = staged.isNotEmpty() || modified.isNotEmpty() || untracked.isNotEmpty() || conflicting.isNotEmpty()
}

data class LocalGitCommit(
    val sha: String,
    val shortSha: String,
    val message: String,
    val authorName: String,
    val timeEpochSec: Long
)

data class LocalFileEntry(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

sealed interface GitOperationProgress {
    data class InProgress(val task: String, val percent: Int) : GitOperationProgress
    data class Completed(val message: String) : GitOperationProgress
    data class Failed(val error: String) : GitOperationProgress
}
