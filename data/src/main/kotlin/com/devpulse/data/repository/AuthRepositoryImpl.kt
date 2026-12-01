package com.devpulse.data.repository

import com.devpulse.data.local.AccountStore
import com.devpulse.data.remote.GitHubApiService
import com.devpulse.domain.model.AuthMethod
import com.devpulse.domain.model.DeviceCodeChallenge
import com.devpulse.domain.model.DeviceFlowPollResult
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.model.TokenValidationResult
import com.devpulse.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val api: GitHubApiService,
    private val accountStore: AccountStore
) : AuthRepository {

    override fun observeAccounts(): Flow<List<GitHubAccount>> = accountStore.accountsFlow

    override fun observeActiveAccount(): Flow<GitHubAccount?> = accountStore.activeAccountFlow

    override suspend fun loginWithPat(token: String, hostUrl: String): Result<TokenValidationResult> = runCatching {
        val cleanToken = token.trim()
        require(cleanToken.isNotBlank()) { "Access token cannot be empty" }
        val cleanHost = hostUrl.trimEnd('/').ifBlank { "https://api.github.com" }
        require(
            cleanHost.startsWith("https://") ||
                cleanHost.startsWith("http://localhost") ||
                cleanHost.startsWith("http://127.0.0.1")
        ) {
            "API Host URL must use HTTPS"
        }
        val response = api.getAuthenticatedUser(authOverride = "Bearer $cleanToken")
        if (!response.isSuccessful) {
            throw IllegalStateException("GitHub rejected token (${response.code()}): ${response.message()}")
        }
        val user = response.body() ?: throw IllegalStateException("Empty user response from GitHub")
        val scopes = response.headers()["X-OAuth-Scopes"]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val account = GitHubAccount(
            id = user.id,
            login = user.login,
            name = user.name,
            email = user.email,
            avatarUrl = user.avatarUrl,
            hostUrl = hostUrl.trimEnd('/').ifBlank { "https://api.github.com" },
            authMethod = AuthMethod.PAT,
            scopes = scopes,
            publicRepos = user.publicRepos,
            totalPrivateRepos = user.totalPrivateRepos,
            followers = user.followers,
            isActive = true
        )
        accountStore.saveAccount(account, cleanToken)
        TokenValidationResult(account, scopes)
    }

    override suspend fun startDeviceFlow(clientId: String): Result<DeviceCodeChallenge> = runCatching {
        require(clientId.isNotBlank()) { "GitHub OAuth App Client ID is required for Browser Device Flow" }
        val res = api.requestDeviceCode(clientId = clientId.trim())
        DeviceCodeChallenge(
            deviceCode = res.deviceCode,
            userCode = res.userCode,
            verificationUri = res.verificationUri,
            expiresInSeconds = res.expiresIn,
            intervalSeconds = res.interval
        )
    }

    override suspend fun pollDeviceFlowToken(clientId: String, deviceCode: String): Result<DeviceFlowPollResult> = runCatching {
        val tokenRes = api.pollDeviceToken(clientId = clientId.trim(), deviceCode = deviceCode)
        when {
            !tokenRes.accessToken.isNullOrBlank() -> {
                val validated = saveOAuthToken(
                    token = tokenRes.accessToken,
                    scopeHeader = tokenRes.scope,
                    method = AuthMethod.DEVICE_FLOW
                )
                DeviceFlowPollResult.Authorized(validated)
            }
            tokenRes.error == "authorization_pending" -> DeviceFlowPollResult.Pending
            tokenRes.error == "slow_down" -> DeviceFlowPollResult.SlowDown
            tokenRes.error == "expired_token" -> throw IllegalStateException("Device code expired. Please generate a new code.")
            tokenRes.error == "access_denied" -> throw IllegalStateException("Authorization was cancelled or denied in browser.")
            !tokenRes.error.isNullOrBlank() -> {
                throw IllegalStateException(tokenRes.errorDescription ?: tokenRes.error)
            }
            else -> DeviceFlowPollResult.Pending
        }
    }

    override suspend fun exchangeOAuthCode(
        clientId: String,
        code: String,
        redirectUri: String,
        codeVerifier: String
    ): Result<TokenValidationResult> = runCatching {
        val tokenRes = api.exchangeOAuthCode(
            clientId = clientId.trim(),
            code = code.trim(),
            redirectUri = redirectUri,
            codeVerifier = codeVerifier
        )
        val accessToken = tokenRes.accessToken
            ?: throw IllegalStateException(tokenRes.errorDescription ?: tokenRes.error ?: "OAuth token exchange failed")
        saveOAuthToken(accessToken, tokenRes.scope, AuthMethod.OAUTH_BROWSER)
    }

    private suspend fun saveOAuthToken(
        token: String,
        scopeHeader: String?,
        method: AuthMethod
    ): TokenValidationResult {
        val userResp = api.getAuthenticatedUser(authOverride = "Bearer $token")
        if (!userResp.isSuccessful) {
            throw IllegalStateException("Failed to fetch user profile (${userResp.code()})")
        }
        val user = userResp.body() ?: throw IllegalStateException("Empty user profile")
        val scopes = scopeHeader?.split(",", " ")?.map { it.trim() }?.filter { it.isNotBlank() }
            ?: userResp.headers()["X-OAuth-Scopes"]?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
            ?: emptyList()

        val account = GitHubAccount(
            id = user.id,
            login = user.login,
            name = user.name,
            email = user.email,
            avatarUrl = user.avatarUrl,
            hostUrl = "https://api.github.com",
            authMethod = method,
            scopes = scopes,
            publicRepos = user.publicRepos,
            totalPrivateRepos = user.totalPrivateRepos,
            followers = user.followers,
            isActive = true
        )
        accountStore.saveAccount(account, token)
        return TokenValidationResult(account, scopes)
    }

    override suspend fun switchAccount(accountId: Long): Result<Unit> = runCatching {
        accountStore.setActiveAccount(accountId)
    }

    override suspend fun removeAccount(accountId: Long): Result<Unit> = runCatching {
        accountStore.removeAccount(accountId)
    }

    override suspend fun refreshActiveAccount(): Result<GitHubAccount> = runCatching {
        val existing = accountStore.activeAccountFlow.first()
            ?: throw IllegalStateException("No active account")
        val token = accountStore.getActiveToken()
            ?: throw IllegalStateException("Missing credentials for active account")
        val response = api.getAuthenticatedUser(authOverride = "Bearer $token")
        if (!response.isSuccessful) {
            throw IllegalStateException("Refresh failed (${response.code()})")
        }
        val user = response.body() ?: throw IllegalStateException("Empty user payload")
        val updated = existing.copy(
            login = user.login,
            name = user.name,
            email = user.email,
            avatarUrl = user.avatarUrl,
            publicRepos = user.publicRepos,
            totalPrivateRepos = user.totalPrivateRepos,
            followers = user.followers
        )
        accountStore.saveAccount(updated, token)
        updated
    }
}
