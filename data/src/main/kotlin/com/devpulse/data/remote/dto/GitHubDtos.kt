package com.devpulse.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

@Serializable
data class UserDto(
    val id: Long,
    val login: String,
    val name: String? = null,
    val email: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("public_repos") val publicRepos: Int = 0,
    @SerialName("total_private_repos") val totalPrivateRepos: Int = 0,
    val followers: Int = 0
)

@Serializable
data class DeviceCodeResponseDto(
    @SerialName("device_code") val deviceCode: String,
    @SerialName("user_code") val userCode: String,
    @SerialName("verification_uri") val verificationUri: String,
    @SerialName("expires_in") val expiresIn: Int = 900,
    val interval: Int = 5
)

@Serializable
data class OAuthTokenResponseDto(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
    val scope: String? = null,
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null
)

@Serializable
data class OwnerDto(
    val login: String,
    @SerialName("avatar_url") val avatarUrl: String? = null
)

@Serializable
data class RepoDto(
    val id: Long,
    val name: String,
    @SerialName("full_name") val fullName: String,
    val owner: OwnerDto,
    val description: String? = null,
    val private: Boolean = false,
    val visibility: String? = null,
    val fork: Boolean = false,
    val archived: Boolean = false,
    @SerialName("default_branch") val defaultBranch: String = "main",
    val language: String? = null,
    @SerialName("stargazers_count") val stargazersCount: Int = 0,
    @SerialName("forks_count") val forksCount: Int = 0,
    @SerialName("open_issues_count") val openIssuesCount: Int = 0,
    @SerialName("watchers_count") val watchersCount: Int = 0,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("clone_url") val cloneUrl: String = "",
    val topics: List<String> = emptyList(),
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class SearchReposResponseDto(
    val items: List<RepoDto> = emptyList()
)

@Serializable
data class CreateRepoBodyDto(
    val name: String,
    val description: String,
    val private: Boolean,
    @SerialName("auto_init") val autoInit: Boolean,
    @SerialName("gitignore_template") val gitignoreTemplate: String? = null,
    @SerialName("license_template") val licenseTemplate: String? = null
)

@Serializable
data class UpdateRepoBodyDto(
    val name: String? = null,
    val description: String? = null,
    val private: Boolean? = null,
    val visibility: String? = null,
    @SerialName("default_branch") val defaultBranch: String? = null,
    val archived: Boolean? = null
)

@Serializable
data class UpdateTopicsBodyDto(
    val names: List<String>
)

@Serializable
data class BranchDto(
    val name: String,
    val commit: BranchCommitRefDto,
    val protected: Boolean = false
)

@Serializable
data class BranchCommitRefDto(
    val sha: String
)

@Serializable
data class CreateRefBodyDto(
    val ref: String,
    val sha: String
)

@Serializable
data class UpdateRefBodyDto(
    val sha: String,
    val force: Boolean = false
)

@Serializable
data class GitRefDto(
    val ref: String,
    @SerialName("object") val obj: GitObjectDto
)

@Serializable
data class GitObjectDto(
    val sha: String,
    val type: String = "commit"
)

@Serializable
data class CommitListItemDto(
    val sha: String,
    val commit: CommitInnerDto,
    val author: OwnerDto? = null
)

@Serializable
data class CommitInnerDto(
    val message: String = "",
    val author: CommitAuthorDto? = null
)

@Serializable
data class CommitAuthorDto(
    val name: String = "",
    val date: String = ""
)

@Serializable
data class CommitDetailDto(
    val sha: String,
    val files: List<DiffFileDto> = emptyList()
)

@Serializable
data class DiffFileDto(
    val filename: String,
    val status: String = "modified",
    val additions: Int = 0,
    val deletions: Int = 0,
    val patch: String? = null
)

@Serializable
data class ContentItemDto(
    val name: String,
    val path: String,
    val type: String = "file",
    val size: Long = 0,
    val sha: String = "",
    val content: String? = null,
    val encoding: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null
)

@Serializable
data class CreateBlobBodyDto(
    val content: String,
    val encoding: String = "utf-8"
)

@Serializable
data class BlobResponseDto(
    val sha: String
)

@Serializable
data class GitCommitDetailDto(
    val sha: String,
    val tree: GitTreeRefDto
)

@Serializable
data class GitTreeRefDto(
    val sha: String
)

@Serializable
data class CreateTreeEntryDto(
    val path: String,
    val mode: String = "100644",
    val type: String = "blob",
    val sha: JsonElement = JsonNull
)

@Serializable
data class CreateTreeBodyDto(
    @SerialName("base_tree") val baseTree: String,
    val tree: List<CreateTreeEntryDto>
)

@Serializable
data class CreateGitCommitBodyDto(
    val message: String,
    val tree: String,
    val parents: List<String>
)

@Serializable
data class CollaboratorDto(
    val login: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("role_name") val roleName: String? = null
)

@Serializable
data class AddCollaboratorBodyDto(
    val permission: String
)

@Serializable
data class SecretsListDto(
    val secrets: List<SecretDto> = emptyList()
)

@Serializable
data class SecretDto(
    val name: String,
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class ReleaseAssetDto(
    val id: Long,
    val name: String,
    val size: Long = 0,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    @SerialName("content_type") val contentType: String = "application/octet-stream"
)

@Serializable
data class ReleaseDto(
    val id: Long,
    @SerialName("tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<ReleaseAssetDto> = emptyList()
)

@Serializable
data class CreateReleaseBodyDto(
    @SerialName("tag_name") val tagName: String,
    @SerialName("target_commitish") val targetCommitish: String,
    val name: String,
    val body: String,
    val draft: Boolean,
    val prerelease: Boolean
)

@Serializable
data class WorkflowsResponseDto(
    val workflows: List<WorkflowDto> = emptyList()
)

@Serializable
data class WorkflowDto(
    val id: Long,
    val name: String,
    val path: String,
    val state: String = "active",
    @SerialName("html_url") val htmlUrl: String = ""
)

@Serializable
data class WorkflowDispatchBodyDto(
    val ref: String,
    val inputs: Map<String, String> = emptyMap()
)

@Serializable
data class WorkflowRunsResponseDto(
    @SerialName("workflow_runs") val workflowRuns: List<WorkflowRunDto> = emptyList()
)

@Serializable
data class WorkflowRunDto(
    val id: Long,
    @SerialName("workflow_id") val workflowId: Long = 0,
    val name: String? = null,
    @SerialName("display_title") val displayTitle: String? = null,
    val status: String? = null,
    val conclusion: String? = null,
    @SerialName("head_branch") val headBranch: String? = null,
    @SerialName("head_sha") val headSha: String = "",
    val actor: OwnerDto? = null,
    val event: String = "",
    @SerialName("run_number") val runNumber: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = ""
)

@Serializable
data class WorkflowJobsResponseDto(
    val jobs: List<WorkflowJobDto> = emptyList()
)

@Serializable
data class WorkflowJobDto(
    val id: Long,
    val name: String,
    val status: String = "queued",
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    val steps: List<WorkflowStepDto> = emptyList()
)

@Serializable
data class WorkflowStepDto(
    val number: Int = 0,
    val name: String = "",
    val status: String = "queued",
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null
)

@Serializable
data class ArtifactsResponseDto(
    val artifacts: List<ArtifactDto> = emptyList()
)

@Serializable
data class ArtifactDto(
    val id: Long,
    val name: String,
    @SerialName("size_in_bytes") val sizeInBytes: Long = 0,
    val expired: Boolean = false,
    @SerialName("archive_download_url") val archiveDownloadUrl: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class PullRequestBranchRefDto(
    val ref: String = ""
)

@Serializable
data class PullRequestDto(
    val id: Long,
    val number: Int,
    val title: String,
    val body: String? = null,
    val state: String = "open",
    val draft: Boolean = false,
    val merged: Boolean = false,
    val user: OwnerDto? = null,
    val head: PullRequestBranchRefDto = PullRequestBranchRefDto(),
    val base: PullRequestBranchRefDto = PullRequestBranchRefDto(),
    val additions: Int = 0,
    val deletions: Int = 0,
    @SerialName("changed_files") val changedFiles: Int = 0,
    @SerialName("mergeable_state") val mergeableState: String? = null,
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = ""
)

@Serializable
data class CreatePullRequestBodyDto(
    val title: String,
    val body: String,
    val head: String,
    val base: String,
    val draft: Boolean = false
)

@Serializable
data class CreateReviewBodyDto(
    val event: String,
    val body: String
)

@Serializable
data class MergePullRequestBodyDto(
    @SerialName("merge_method") val mergeMethod: String,
    @SerialName("commit_title") val commitTitle: String? = null
)

@Serializable
data class LabelDto(
    val name: String
)

@Serializable
data class IssueDto(
    val id: Long,
    val number: Int,
    val title: String,
    val body: String? = null,
    val state: String = "open",
    val user: OwnerDto? = null,
    val labels: List<LabelDto> = emptyList(),
    val comments: Int = 0,
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("repository_url") val repositoryUrl: String = ""
)

@Serializable
data class SearchIssuesResponseDto(
    val items: List<IssueDto> = emptyList()
)

@Serializable
data class CreateIssueBodyDto(
    val title: String,
    val body: String,
    val labels: List<String> = emptyList()
)

@Serializable
data class UpdateIssueBodyDto(
    val state: String
)

@Serializable
data class IssueCommentDto(
    val id: Long,
    val user: OwnerDto? = null,
    val body: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CreateCommentBodyDto(
    val body: String
)

@Serializable
data class NotificationSubjectDto(
    val title: String = "",
    val type: String = "",
    val url: String? = null
)

@Serializable
data class NotificationRepoDto(
    @SerialName("full_name") val fullName: String = ""
)

@Serializable
data class NotificationDto(
    val id: String,
    val unread: Boolean = true,
    val reason: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val subject: NotificationSubjectDto = NotificationSubjectDto(),
    val repository: NotificationRepoDto = NotificationRepoDto()
)

@Serializable
data class EventRepoDto(
    val name: String = ""
)

@Serializable
data class ActivityEventDto(
    val id: String,
    val type: String = "",
    val actor: OwnerDto? = null,
    val repo: EventRepoDto = EventRepoDto(),
    @SerialName("created_at") val createdAt: String = ""
)
