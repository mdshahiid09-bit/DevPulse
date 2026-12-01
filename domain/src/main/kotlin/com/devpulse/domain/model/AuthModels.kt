package com.devpulse.domain.model

enum class AuthMethod {
    PAT,
    DEVICE_FLOW,
    OAUTH_BROWSER
}

data class GitHubAccount(
    val id: Long,
    val login: String,
    val name: String?,
    val email: String?,
    val avatarUrl: String?,
    val hostUrl: String = "https://api.github.com",
    val authMethod: AuthMethod,
    val scopes: List<String> = emptyList(),
    val publicRepos: Int = 0,
    val totalPrivateRepos: Int = 0,
    val followers: Int = 0,
    val isActive: Boolean = false
)

data class DeviceCodeChallenge(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int
)

data class TokenValidationResult(
    val account: GitHubAccount,
    val scopes: List<String>
)

sealed interface DeviceFlowPollResult {
    data class Authorized(val result: TokenValidationResult) : DeviceFlowPollResult
    data object Pending : DeviceFlowPollResult
    data object SlowDown : DeviceFlowPollResult
}
