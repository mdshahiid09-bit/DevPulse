package com.devpulse.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GistFileDto(
    val filename: String = "",
    val language: String? = null,
    val size: Int = 0,
    val content: String? = null,
    @SerialName("raw_url") val rawUrl: String? = null
)

@Serializable
data class GistDto(
    val id: String,
    val description: String? = null,
    val public: Boolean = false,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val files: Map<String, GistFileDto> = emptyMap()
)

@Serializable
data class CreateGistFileBodyDto(
    val content: String
)

@Serializable
data class CreateGistBodyDto(
    val description: String,
    val public: Boolean,
    val files: Map<String, CreateGistFileBodyDto>
)

@Serializable
data class UpdateGistBodyDto(
    val description: String? = null,
    val files: Map<String, CreateGistFileBodyDto?> = emptyMap()
)

@Serializable
data class RepoTagDto(
    val name: String,
    val commit: BranchCommitRefDto,
    @SerialName("zipball_url") val zipballUrl: String = ""
)

@Serializable
data class CompareCommitsResponseDto(
    val status: String = "",
    @SerialName("ahead_by") val aheadBy: Int = 0,
    @SerialName("behind_by") val behindBy: Int = 0,
    @SerialName("total_commits") val totalCommits: Int = 0,
    val commits: List<CommitListItemDto> = emptyList(),
    val files: List<DiffFileDto> = emptyList()
)

@Serializable
data class SearchUserDto(
    val id: Long,
    val login: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val type: String = "User"
)

@Serializable
data class SearchUsersResponseDto(
    val items: List<SearchUserDto> = emptyList()
)

@Serializable
data class SearchCodeRepoDto(
    @SerialName("full_name") val fullName: String = ""
)

@Serializable
data class SearchCodeItemDto(
    val name: String = "",
    val path: String = "",
    val repository: SearchCodeRepoDto = SearchCodeRepoDto(),
    @SerialName("html_url") val htmlUrl: String = ""
)

@Serializable
data class SearchCodeResponseDto(
    val items: List<SearchCodeItemDto> = emptyList()
)

@Serializable
data class ActionsPublicKeyDto(
    @SerialName("key_id") val keyId: String,
    val key: String
)

@Serializable
data class PutSecretBodyDto(
    @SerialName("encrypted_value") val encryptedValue: String,
    @SerialName("key_id") val keyId: String
)

@Serializable
data class UpdatePullRequestBodyDto(
    val title: String? = null,
    val body: String? = null,
    val state: String? = null
)

@Serializable
data class UpdateReleaseBodyDto(
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean? = null,
    val prerelease: Boolean? = null
)

@Serializable
data class DependabotPackageDto(
    val name: String = ""
)

@Serializable
data class DependabotAdvisoryDto(
    val severity: String = "unknown",
    val summary: String = ""
)

@Serializable
data class DependabotVulnerabilityDto(
    @SerialName("package") val pkg: DependabotPackageDto = DependabotPackageDto()
)

@Serializable
data class DependabotAlertDto(
    val number: Int,
    val state: String = "open",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("security_advisory") val advisory: DependabotAdvisoryDto = DependabotAdvisoryDto(),
    @SerialName("security_vulnerability") val vulnerability: DependabotVulnerabilityDto = DependabotVulnerabilityDto()
)

@Serializable
data class GitHubPagesSourceDto(
    val branch: String? = null,
    val path: String? = null
)

@Serializable
data class GitHubPagesDto(
    @SerialName("html_url") val htmlUrl: String? = null,
    val status: String? = null,
    val source: GitHubPagesSourceDto? = null
)
