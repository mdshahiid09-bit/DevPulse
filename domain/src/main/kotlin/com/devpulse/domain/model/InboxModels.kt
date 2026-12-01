package com.devpulse.domain.model

enum class InboxTab {
    PULL_REQUESTS,
    ISSUES,
    NOTIFICATIONS
}

enum class PullRequestMergeMethod(val apiValue: String, val label: String) {
    MERGE("merge", "Create a merge commit"),
    SQUASH("squash", "Squash and merge"),
    REBASE("rebase", "Rebase and merge")
}

enum class PullRequestReviewEvent(val apiValue: String, val label: String) {
    APPROVE("APPROVE", "Approve"),
    REQUEST_CHANGES("REQUEST_CHANGES", "Request changes"),
    COMMENT("COMMENT", "Comment")
}

data class PullRequest(
    val id: Long,
    val number: Int,
    val title: String,
    val body: String,
    val state: String,
    val isDraft: Boolean,
    val isMerged: Boolean,
    val authorLogin: String,
    val authorAvatarUrl: String?,
    val headBranch: String,
    val baseBranch: String,
    val repoFullName: String,
    val additions: Int = 0,
    val deletions: Int = 0,
    val changedFiles: Int = 0,
    val mergeableState: String? = null,
    val updatedAt: String,
    val htmlUrl: String
)

data class Issue(
    val id: Long,
    val number: Int,
    val title: String,
    val body: String,
    val state: String,
    val authorLogin: String,
    val authorAvatarUrl: String?,
    val labels: List<String> = emptyList(),
    val commentsCount: Int = 0,
    val repoFullName: String,
    val updatedAt: String,
    val htmlUrl: String
)

data class IssueComment(
    val id: Long,
    val authorLogin: String,
    val authorAvatarUrl: String?,
    val body: String,
    val createdAt: String
)

data class NotificationItem(
    val id: String,
    val title: String,
    val reason: String,
    val subjectType: String,
    val repoFullName: String,
    val unread: Boolean,
    val updatedAt: String,
    val subjectUrl: String?
)

data class ActivityEvent(
    val id: String,
    val type: String,
    val actorLogin: String,
    val actorAvatarUrl: String?,
    val repoName: String,
    val summary: String,
    val createdAt: String
)
