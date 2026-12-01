package com.devpulse.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.devpulse.domain.model.AppSettings
import com.devpulse.domain.model.AuthMethod
import com.devpulse.domain.model.GitHubAccount
import com.devpulse.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.devPulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "devpulse_prefs")

@Serializable
data class StoredAccountDto(
    val id: Long,
    val login: String,
    val name: String? = null,
    val email: String? = null,
    val avatarUrl: String? = null,
    val hostUrl: String = "https://api.github.com",
    val authMethod: String = AuthMethod.PAT.name,
    val scopes: List<String> = emptyList(),
    val publicRepos: Int = 0,
    val totalPrivateRepos: Int = 0,
    val followers: Int = 0
)

@Singleton
class AccountStore @Inject constructor(
    private val context: Context,
    private val json: Json
) {
    private val encryptedPrefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "devpulse_secure_tokens",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.getSharedPreferences("devpulse_tokens_fallback", Context.MODE_PRIVATE)
        }
    }

    private object Keys {
        val ACCOUNTS_JSON = stringPreferencesKey("accounts_json")
        val ACTIVE_ACCOUNT_ID = longPreferencesKey("active_account_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val CI_ALERTS = booleanPreferencesKey("ci_alerts")
        val POLL_INTERVAL = intPreferencesKey("poll_interval_minutes")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val PINNED_WIDGET_REPO = stringPreferencesKey("pinned_widget_repo")
        val OAUTH_CLIENT_ID = stringPreferencesKey("custom_oauth_client_id")
    }

    val accountsFlow: Flow<List<GitHubAccount>> = context.devPulseDataStore.data.map { prefs ->
        val activeId = prefs[Keys.ACTIVE_ACCOUNT_ID]
        val list = decodeAccounts(prefs[Keys.ACCOUNTS_JSON])
        list.map { dto ->
            GitHubAccount(
                id = dto.id,
                login = dto.login,
                name = dto.name,
                email = dto.email,
                avatarUrl = dto.avatarUrl,
                hostUrl = dto.hostUrl,
                authMethod = runCatching { AuthMethod.valueOf(dto.authMethod) }.getOrDefault(AuthMethod.PAT),
                scopes = dto.scopes,
                publicRepos = dto.publicRepos,
                totalPrivateRepos = dto.totalPrivateRepos,
                followers = dto.followers,
                isActive = dto.id == activeId
            )
        }
    }

    val activeAccountFlow: Flow<GitHubAccount?> = accountsFlow.map { accounts ->
        accounts.firstOrNull { it.isActive } ?: accounts.firstOrNull()
    }

    val settingsFlow: Flow<AppSettings> = context.devPulseDataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            ciAlertsEnabled = prefs[Keys.CI_ALERTS] ?: true,
            pollIntervalMinutes = prefs[Keys.POLL_INTERVAL] ?: 15,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            pinnedWidgetRepoFullName = prefs[Keys.PINNED_WIDGET_REPO],
            customOAuthClientId = prefs[Keys.OAUTH_CLIENT_ID] ?: ""
        )
    }

    suspend fun saveAccount(account: GitHubAccount, token: String) {
        encryptedPrefs.edit().putString("token_${account.id}", token).apply()
        context.devPulseDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[Keys.ACCOUNTS_JSON]).toMutableList()
            current.removeAll { it.id == account.id }
            current.add(
                0,
                StoredAccountDto(
                    id = account.id,
                    login = account.login,
                    name = account.name,
                    email = account.email,
                    avatarUrl = account.avatarUrl,
                    hostUrl = account.hostUrl,
                    authMethod = account.authMethod.name,
                    scopes = account.scopes,
                    publicRepos = account.publicRepos,
                    totalPrivateRepos = account.totalPrivateRepos,
                    followers = account.followers
                )
            )
            prefs[Keys.ACCOUNTS_JSON] = json.encodeToString(current)
            prefs[Keys.ACTIVE_ACCOUNT_ID] = account.id
        }
    }

    suspend fun setActiveAccount(accountId: Long) {
        context.devPulseDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ACCOUNT_ID] = accountId
        }
    }

    suspend fun removeAccount(accountId: Long) {
        encryptedPrefs.edit().remove("token_$accountId").apply()
        context.devPulseDataStore.edit { prefs ->
            val current = decodeAccounts(prefs[Keys.ACCOUNTS_JSON]).filterNot { it.id == accountId }
            prefs[Keys.ACCOUNTS_JSON] = json.encodeToString(current)
            if (prefs[Keys.ACTIVE_ACCOUNT_ID] == accountId) {
                val next = current.firstOrNull()?.id
                if (next != null) {
                    prefs[Keys.ACTIVE_ACCOUNT_ID] = next
                } else {
                    prefs.remove(Keys.ACTIVE_ACCOUNT_ID)
                }
            }
        }
    }

    suspend fun getActiveToken(): String? {
        val active = activeAccountFlow.first() ?: return null
        return encryptedPrefs.getString("token_${active.id}", null)
    }

    fun getActiveTokenBlocking(): String? {
        val activeId = kotlinx.coroutines.runBlocking {
            activeAccountFlow.first()?.id
        } ?: return null
        return encryptedPrefs.getString("token_$activeId", null)
    }

    fun getActiveHostBlocking(): String {
        return kotlinx.coroutines.runBlocking {
            activeAccountFlow.first()?.hostUrl ?: "https://api.github.com"
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.devPulseDataStore.edit { prefs ->
            val current = AppSettings(
                themeMode = runCatching {
                    ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
                }.getOrDefault(ThemeMode.SYSTEM),
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
                biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
                ciAlertsEnabled = prefs[Keys.CI_ALERTS] ?: true,
                pollIntervalMinutes = prefs[Keys.POLL_INTERVAL] ?: 15,
                autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
                pinnedWidgetRepoFullName = prefs[Keys.PINNED_WIDGET_REPO],
                customOAuthClientId = prefs[Keys.OAUTH_CLIENT_ID] ?: ""
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = updated.dynamicColor
            prefs[Keys.BIOMETRIC_LOCK] = updated.biometricLockEnabled
            prefs[Keys.CI_ALERTS] = updated.ciAlertsEnabled
            prefs[Keys.POLL_INTERVAL] = updated.pollIntervalMinutes
            prefs[Keys.AUTO_CHECK_UPDATES] = updated.autoCheckUpdates
            val pinnedRepo = updated.pinnedWidgetRepoFullName
            if (pinnedRepo != null) {
                prefs[Keys.PINNED_WIDGET_REPO] = pinnedRepo
            } else {
                prefs.remove(Keys.PINNED_WIDGET_REPO)
            }
            prefs[Keys.OAUTH_CLIENT_ID] = updated.customOAuthClientId
        }
    }

    private fun decodeAccounts(raw: String?): List<StoredAccountDto> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<StoredAccountDto>>(raw) }.getOrDefault(emptyList())
    }
}
