package com.devpulse.data.repository

import android.content.Context
import com.devpulse.data.local.AccountStore
import com.devpulse.data.local.RepoDao
import com.devpulse.data.local.WorkflowRunDao
import com.devpulse.data.remote.RateLimitMonitor
import com.devpulse.domain.model.AppSettings
import com.devpulse.domain.model.RateLimitInfo
import com.devpulse.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class SettingsRepositoryImpl @Inject constructor(
    private val context: Context,
    private val accountStore: AccountStore,
    private val repoDao: RepoDao,
    private val workflowRunDao: WorkflowRunDao,
    private val rateLimitMonitor: RateLimitMonitor
) : SettingsRepository {

    override fun observeSettings(): Flow<AppSettings> = accountStore.settingsFlow

    override fun observeRateLimit(): Flow<RateLimitInfo> = rateLimitMonitor.rateLimit

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        accountStore.updateSettings(transform)
    }

    override suspend fun setPin(pin: String?) {
        accountStore.savePin(pin)
    }

    override suspend fun verifyPin(pin: String): Boolean = accountStore.verifyPin(pin)

    override suspend fun clearOfflineCache() {
        repoDao.clearRepos()
        workflowRunDao.clearRuns()
        withContext(Dispatchers.IO) {
            File(context.cacheDir, "updates").deleteRecursively()
        }
    }

    override suspend fun wipeAllData() {
        clearOfflineCache()
        withContext(Dispatchers.IO) {
            File(context.filesDir, "git_workspaces").deleteRecursively()
            File(context.filesDir, "editor_drafts").deleteRecursively()
        }
        accountStore.wipeAllData()
    }
}
