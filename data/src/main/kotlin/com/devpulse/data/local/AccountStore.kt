package com.devpulse.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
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
import java.security.MessageDigest
import java.security.SecureRandom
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
        createEncryptedPrefs()
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        fun build(): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                context,
                "devpulse_secure_tokens",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
        return try {
            build()
        } catch (e: Exception) {
            // If Keystore entry was invalidated (e.g. restore/biometric reset), clear corrupted file and recreate.
            // Never fall back to unencrypted SharedPreferences for tokens.
            runCatching {
                context.deleteSharedPreferences("devpulse_secure_tokens")
            }
            build()
        }
    }

    private object Keys {
        val ACCOUNTS_JSON = stringPreferencesKey("accounts_json")
        val ACTIVE_ACCOUNT_ID = longPreferencesKey("active_account_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val HAS_PIN_LOCK = booleanPreferencesKey("has_pin_lock")
        val AUTO_LOCK_TIMEOUT = intPreferencesKey("auto_lock_timeout_seconds")
        val CI_ALERTS = booleanPreferencesKey("ci_alerts")
        val POLL_INTERVAL = intPreferencesKey("poll_interval_minutes")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val PINNED_WIDGET_REPO = stringPreferencesKey("pinned_widget_repo")
        val OAUTH_CLIENT_ID = stringPreferencesKey("custom_oauth_client_id")
        val GIT_USER_NAME = stringPreferencesKey("git_user_name")
        val GIT_USER_EMAIL = stringPreferencesKey("git_user_email")
        val DEFAULT_COMMIT_TEMPLATE = stringPreferencesKey("default_commit_template")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size_sp")
        val EDITOR_TAB_SIZE = intPreferencesKey("editor_tab_size")
        val EDITOR_AUTO_SAVE = booleanPreferencesKey("editor_auto_save")
        val DEFAULT_BRANCH_NAME = stringPreferencesKey("default_branch_name")
        val DEFAULT_REPO_FULL_NAME = stringPreferencesKey("default_repo_full_name")
        val BUILD_PREFER_RELEASE = booleanPreferencesKey("build_prefer_release")
        val NOTIFIED_RUN_IDS = stringPreferencesKey("notified_run_ids")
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
        mapSettings(prefs)
    }

    private fun mapSettings(prefs: Preferences): AppSettings = AppSettings(
        themeMode = runCatching {
            ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM),
        dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
        biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
        hasPinLock = prefs[Keys.HAS_PIN_LOCK] ?: false,
        autoLockTimeoutSeconds = prefs[Keys.AUTO_LOCK_TIMEOUT] ?: 60,
        ciAlertsEnabled = prefs[Keys.CI_ALERTS] ?: true,
        pollIntervalMinutes = prefs[Keys.POLL_INTERVAL] ?: 15,
        autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
        pinnedWidgetRepoFullName = prefs[Keys.PINNED_WIDGET_REPO],
        customOAuthClientId = prefs[Keys.OAUTH_CLIENT_ID] ?: "",
        gitUserName = prefs[Keys.GIT_USER_NAME] ?: "",
        gitUserEmail = prefs[Keys.GIT_USER_EMAIL] ?: "",
        defaultCommitTemplate = prefs[Keys.DEFAULT_COMMIT_TEMPLATE] ?: "",
        editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
        editorTabSize = prefs[Keys.EDITOR_TAB_SIZE] ?: 4,
        editorAutoSave = prefs[Keys.EDITOR_AUTO_SAVE] ?: true,
        defaultBranchName = prefs[Keys.DEFAULT_BRANCH_NAME] ?: "main",
        defaultRepoFullName = prefs[Keys.DEFAULT_REPO_FULL_NAME],
        buildPreferRelease = prefs[Keys.BUILD_PREFER_RELEASE] ?: false
    )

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

    suspend fun savePin(pin: String?) {
        if (pin.isNullOrBlank()) {
            encryptedPrefs.edit().remove("pin_hash").remove("pin_salt").apply()
            updateSettings { it.copy(hasPinLock = false) }
        } else {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val hash = hashPin(pin, salt)
            encryptedPrefs.edit()
                .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("pin_hash", hash)
                .apply()
            updateSettings { it.copy(hasPinLock = true) }
        }
    }

    fun verifyPin(pin: String): Boolean {
        val saltStr = encryptedPrefs.getString("pin_salt", null) ?: return false
        val expectedHash = encryptedPrefs.getString("pin_hash", null) ?: return false
        val salt = runCatching { Base64.decode(saltStr, Base64.NO_WRAP) }.getOrNull() ?: return false
        val actualHash = hashPin(pin, salt)
        return MessageDigest.isEqual(actualHash.toByteArray(), expectedHash.toByteArray())
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val bytes = digest.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.devPulseDataStore.edit { prefs ->
            val current = mapSettings(prefs)
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = updated.dynamicColor
            prefs[Keys.BIOMETRIC_LOCK] = updated.biometricLockEnabled
            prefs[Keys.HAS_PIN_LOCK] = updated.hasPinLock
            prefs[Keys.AUTO_LOCK_TIMEOUT] = updated.autoLockTimeoutSeconds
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
            prefs[Keys.GIT_USER_NAME] = updated.gitUserName
            prefs[Keys.GIT_USER_EMAIL] = updated.gitUserEmail
            prefs[Keys.DEFAULT_COMMIT_TEMPLATE] = updated.defaultCommitTemplate
            prefs[Keys.EDITOR_FONT_SIZE] = updated.editorFontSizeSp
            prefs[Keys.EDITOR_TAB_SIZE] = updated.editorTabSize
            prefs[Keys.EDITOR_AUTO_SAVE] = updated.editorAutoSave
            prefs[Keys.DEFAULT_BRANCH_NAME] = updated.defaultBranchName
            val defRepo = updated.defaultRepoFullName
            if (defRepo != null) {
                prefs[Keys.DEFAULT_REPO_FULL_NAME] = defRepo
            } else {
                prefs.remove(Keys.DEFAULT_REPO_FULL_NAME)
            }
            prefs[Keys.BUILD_PREFER_RELEASE] = updated.buildPreferRelease
        }
    }

    suspend fun getNotifiedRunIds(): Set<Long> {
        val raw = context.devPulseDataStore.data.first()[Keys.NOTIFIED_RUN_IDS] ?: return emptySet()
        return raw.split(",").mapNotNull { it.toLongOrNull() }.toSet()
    }

    suspend fun markRunIdNotified(runId: Long) {
        context.devPulseDataStore.edit { prefs ->
            val existing = (prefs[Keys.NOTIFIED_RUN_IDS] ?: "")
                .split(",")
                .mapNotNull { it.toLongOrNull() }
                .toMutableList()
            if (runId !in existing) {
                existing.add(0, runId)
            }
            prefs[Keys.NOTIFIED_RUN_IDS] = existing.take(50).joinToString(",")
        }
    }

    suspend fun wipeAllData() {
        encryptedPrefs.edit().clear().apply()
        context.devPulseDataStore.edit { it.clear() }
    }

    private fun decodeAccounts(raw: String?): List<StoredAccountDto> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<StoredAccountDto>>(raw) }.getOrDefault(emptyList())
    }
}
