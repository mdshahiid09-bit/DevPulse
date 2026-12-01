package com.devpulse.data.remote

import com.devpulse.data.local.CachedRepoEntity
import com.devpulse.data.local.CachedWorkflowRunEntity
import com.devpulse.data.remote.dto.ActivityEventDto
import com.devpulse.data.remote.dto.ArtifactDto
import com.devpulse.data.remote.dto.BranchDto
import com.devpulse.data.remote.dto.CollaboratorDto
import com.devpulse.data.remote.dto.CommitListItemDto
import com.devpulse.data.remote.dto.ContentItemDto
import com.devpulse.data.remote.dto.DiffFileDto
import com.devpulse.data.remote.dto.IssueCommentDto
import com.devpulse.data.remote.dto.IssueDto
import com.devpulse.data.remote.dto.NotificationDto
import com.devpulse.data.remote.dto.PullRequestDto
import com.devpulse.data.remote.dto.ReleaseDto
import com.devpulse.data.remote.dto.RepoDto
import com.devpulse.data.remote.dto.SecretDto
import com.devpulse.data.remote.dto.WorkflowDto
import com.devpulse.data.remote.dto.WorkflowJobDto
import com.devpulse.data.remote.dto.WorkflowRunDto
import com.devpulse.domain.model.ActivityEvent
import com.devpulse.domain.model.CommitDiffFile
import com.devpulse.domain.model.Issue
import com.devpulse.domain.model.IssueComment
import com.devpulse.domain.model.NotificationItem
import com.devpulse.domain.model.PullRequest
import com.devpulse.domain.model.ReleaseAsset
import com.devpulse.domain.model.ReleaseInfo
import com.devpulse.domain.model.RepoBranch
import com.devpulse.domain.model.RepoCollaborator
import com.devpulse.domain.model.RepoCommit
import com.devpulse.domain.model.RepoContentItem
import com.devpulse.domain.model.RepoSecret
import com.devpulse.domain.model.RepoVisibility
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.WorkflowArtifact
import com.devpulse.domain.model.WorkflowDefinition
import com.devpulse.domain.model.WorkflowJob
import com.devpulse.domain.model.WorkflowRun
import com.devpulse.domain.model.WorkflowStep

fun RepoDto.toDomain(isPinned: Boolean = false, isStarred: Boolean = false): Repository = Repository(
    id = id,
    name = name,
    fullName = fullName,
    ownerLogin = owner.login,
    ownerAvatarUrl = owner.avatarUrl,
    description = description,
    visibility = if (private || visibility == "private") RepoVisibility.PRIVATE else RepoVisibility.PUBLIC,
    isPrivate = private,
    isFork = fork,
    isArchived = archived,
    defaultBranch = defaultBranch,
    language = language,
    starsCount = stargazersCount,
    forksCount = forksCount,
    openIssuesCount = openIssuesCount,
    watchersCount = watchersCount,
    htmlUrl = htmlUrl,
    cloneUrl = cloneUrl,
    topics = topics,
    updatedAt = updatedAt,
    isStarred = isStarred,
    isPinned = isPinned
)

fun Repository.toEntity(): CachedRepoEntity = CachedRepoEntity(
    id = id,
    name = name,
    fullName = fullName,
    ownerLogin = ownerLogin,
    ownerAvatarUrl = ownerAvatarUrl,
    description = description,
    isPrivate = isPrivate,
    isFork = isFork,
    isArchived = isArchived,
    defaultBranch = defaultBranch,
    language = language,
    starsCount = starsCount,
    forksCount = forksCount,
    openIssuesCount = openIssuesCount,
    watchersCount = watchersCount,
    htmlUrl = htmlUrl,
    cloneUrl = cloneUrl,
    topicsCsv = topics.joinToString(","),
    updatedAt = updatedAt
)

fun CachedRepoEntity.toDomain(pinnedSet: Set<String>): Repository = Repository(
    id = id,
    name = name,
    fullName = fullName,
    ownerLogin = ownerLogin,
    ownerAvatarUrl = ownerAvatarUrl,
    description = description,
    visibility = if (isPrivate) RepoVisibility.PRIVATE else RepoVisibility.PUBLIC,
    isPrivate = isPrivate,
    isFork = isFork,
    isArchived = isArchived,
    defaultBranch = defaultBranch,
    language = language,
    starsCount = starsCount,
    forksCount = forksCount,
    openIssuesCount = openIssuesCount,
    watchersCount = watchersCount,
    htmlUrl = htmlUrl,
    cloneUrl = cloneUrl,
    topics = topicsCsv.split(",").filter { it.isNotBlank() },
    updatedAt = updatedAt,
    isPinned = fullName in pinnedSet
)

fun BranchDto.toDomain(): RepoBranch = RepoBranch(
    name = name,
    commitSha = commit.sha,
    isProtected = protected
)

fun CommitListItemDto.toDomain(): RepoCommit = RepoCommit(
    sha = sha,
    message = commit.message,
    authorName = commit.author?.name ?: author?.login ?: "Unknown",
    authorAvatarUrl = author?.avatarUrl,
    date = commit.author?.date ?: ""
)

fun DiffFileDto.toDomain(): CommitDiffFile = CommitDiffFile(
    filename = filename,
    status = status,
    additions = additions,
    deletions = deletions,
    patch = patch
)

fun ContentItemDto.toDomain(): RepoContentItem = RepoContentItem(
    name = name,
    path = path,
    type = when (type) {
        "dir" -> RepoContentItem.ContentType.DIR
        "symlink" -> RepoContentItem.ContentType.SYMLINK
        "submodule" -> RepoContentItem.ContentType.SUBMODULE
        else -> RepoContentItem.ContentType.FILE
    },
    size = size,
    sha = sha,
    downloadUrl = downloadUrl
)

fun CollaboratorDto.toDomain(): RepoCollaborator = RepoCollaborator(
    login = login,
    avatarUrl = avatarUrl,
    permission = roleName ?: "write"
)

fun SecretDto.toDomain(): RepoSecret = RepoSecret(
    name = name,
    updatedAt = updatedAt
)

fun ReleaseDto.toDomain(): ReleaseInfo = ReleaseInfo(
    id = id,
    tagName = tagName,
    name = name ?: tagName,
    body = body ?: "",
    isDraft = draft,
    isPrerelease = prerelease,
    publishedAt = publishedAt ?: createdAt ?: "",
    htmlUrl = htmlUrl,
    assets = assets.map {
        ReleaseAsset(
            id = it.id,
            name = it.name,
            sizeBytes = it.size,
            downloadUrl = it.browserDownloadUrl,
            contentType = it.contentType
        )
    }
)

fun WorkflowDto.toDomain(): WorkflowDefinition = WorkflowDefinition(
    id = id,
    name = name,
    path = path,
    state = state,
    htmlUrl = htmlUrl
)

fun WorkflowRunDto.toDomain(repoFullName: String): WorkflowRun = WorkflowRun(
    id = id,
    workflowId = workflowId,
    name = name ?: "Workflow",
    displayTitle = displayTitle ?: name ?: "Run #$runNumber",
    status = status ?: "unknown",
    conclusion = conclusion,
    branch = headBranch,
    commitSha = headSha,
    actorLogin = actor?.login,
    actorAvatarUrl = actor?.avatarUrl,
    event = event,
    runNumber = runNumber,
    createdAt = createdAt,
    updatedAt = updatedAt,
    htmlUrl = htmlUrl,
    repoFullName = repoFullName
)

fun WorkflowRun.toEntity(): CachedWorkflowRunEntity = CachedWorkflowRunEntity(
    id = id,
    workflowId = workflowId,
    name = name,
    displayTitle = displayTitle,
    status = status,
    conclusion = conclusion,
    branch = branch,
    commitSha = commitSha,
    actorLogin = actorLogin,
    actorAvatarUrl = actorAvatarUrl,
    event = event,
    runNumber = runNumber,
    createdAt = createdAt,
    updatedAt = updatedAt,
    htmlUrl = htmlUrl,
    repoFullName = repoFullName
)

fun CachedWorkflowRunEntity.toDomain(): WorkflowRun = WorkflowRun(
    id = id,
    workflowId = workflowId,
    name = name,
    displayTitle = displayTitle,
    status = status,
    conclusion = conclusion,
    branch = branch,
    commitSha = commitSha,
    actorLogin = actorLogin,
    actorAvatarUrl = actorAvatarUrl,
    event = event,
    runNumber = runNumber,
    createdAt = createdAt,
    updatedAt = updatedAt,
    htmlUrl = htmlUrl,
    repoFullName = repoFullName
)

fun WorkflowJobDto.toDomain(): WorkflowJob = WorkflowJob(
    id = id,
    name = name,
    status = status,
    conclusion = conclusion,
    startedAt = startedAt,
    completedAt = completedAt,
    steps = steps.map {
        WorkflowStep(
            number = it.number,
            name = it.name,
            status = it.status,
            conclusion = it.conclusion,
            startedAt = it.startedAt,
            completedAt = it.completedAt
        )
    }
)

fun ArtifactDto.toDomain(): WorkflowArtifact = WorkflowArtifact(
    id = id,
    name = name,
    sizeInBytes = sizeInBytes,
    expired = expired,
    archiveDownloadUrl = archiveDownloadUrl,
    createdAt = createdAt
)

fun PullRequestDto.toDomain(repoFullName: String): PullRequest = PullRequest(
    id = id,
    number = number,
    title = title,
    body = body ?: "",
    state = state,
    isDraft = draft,
    isMerged = merged,
    authorLogin = user?.login ?: "unknown",
    authorAvatarUrl = user?.avatarUrl,
    headBranch = head.ref,
    baseBranch = base.ref,
    repoFullName = repoFullName,
    additions = additions,
    deletions = deletions,
    changedFiles = changedFiles,
    mergeableState = mergeableState,
    updatedAt = updatedAt,
    htmlUrl = htmlUrl
)

fun IssueDto.toDomain(repoFullNameOverride: String? = null): Issue {
    val parsedRepo = repoFullNameOverride ?: repositoryUrl.substringAfter("/repos/", "")
    return Issue(
        id = id,
        number = number,
        title = title,
        body = body ?: "",
        state = state,
        authorLogin = user?.login ?: "unknown",
        authorAvatarUrl = user?.avatarUrl,
        labels = labels.map { it.name },
        commentsCount = comments,
        repoFullName = parsedRepo,
        updatedAt = updatedAt,
        htmlUrl = htmlUrl
    )
}

fun IssueCommentDto.toDomain(): IssueComment = IssueComment(
    id = id,
    authorLogin = user?.login ?: "unknown",
    authorAvatarUrl = user?.avatarUrl,
    body = body,
    createdAt = createdAt
)

fun NotificationDto.toDomain(): NotificationItem = NotificationItem(
    id = id,
    title = subject.title,
    reason = reason,
    subjectType = subject.type,
    repoFullName = repository.fullName,
    unread = unread,
    updatedAt = updatedAt,
    subjectUrl = subject.url
)

fun ActivityEventDto.toDomain(): ActivityEvent = ActivityEvent(
    id = id,
    type = type.removeSuffix("Event"),
    actorLogin = actor?.login ?: "unknown",
    actorAvatarUrl = actor?.avatarUrl,
    repoName = repo.name,
    summary = "${actor?.login ?: "Someone"} triggered ${type.removeSuffix("Event")} in ${repo.name}",
    createdAt = createdAt
)
