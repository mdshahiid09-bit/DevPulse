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
    val ciAlertsEnabled: Boolean = true,
    val pollIntervalMinutes: Int = 15,
    val autoCheckUpdates: Boolean = true,
    val pinnedWidgetRepoFullName: String? = null,
    val customOAuthClientId: String = ""
)
