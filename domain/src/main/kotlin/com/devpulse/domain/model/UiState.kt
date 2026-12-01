package com.devpulse.domain.model

sealed interface AsyncState<out T> {
    data object Loading : AsyncState<Nothing>
    data class Success<T>(
        val data: T,
        val isRefreshing: Boolean = false,
        val isFromCache: Boolean = false
    ) : AsyncState<T>
    data class Empty(
        val title: String,
        val message: String,
        val actionLabel: String? = null
    ) : AsyncState<Nothing>
    data class Error(
        val message: String,
        val details: String? = null,
        val isOffline: Boolean = false
    ) : AsyncState<Nothing>
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val hasPinLock: Boolean = false,
    val autoLockTimeoutSeconds: Int = 60,
    val ciAlertsEnabled: Boolean = true,
    val pollIntervalMinutes: Int = 15,
    val autoCheckUpdates: Boolean = true,
    val pinnedWidgetRepoFullName: String? = null,
    val customOAuthClientId: String = "",
    val gitUserName: String = "",
    val gitUserEmail: String = "",
    val defaultCommitTemplate: String = "",
    val editorFontSizeSp: Int = 13,
    val editorTabSize: Int = 4,
    val editorAutoSave: Boolean = true,
    val defaultBranchName: String = "main",
    val defaultRepoFullName: String? = null,
    val buildPreferRelease: Boolean = false
)

data class RateLimitInfo(
    val limit: Int = 5000,
    val remaining: Int = 5000,
    val resetEpochSeconds: Long = 0L,
    val isRateLimited: Boolean = false
)
