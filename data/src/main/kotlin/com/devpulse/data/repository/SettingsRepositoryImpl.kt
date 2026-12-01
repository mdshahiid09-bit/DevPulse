package com.devpulse.data.repository

import com.devpulse.data.local.AccountStore
import com.devpulse.data.local.RepoDao
import com.devpulse.data.local.WorkflowRunDao
import com.devpulse.domain.model.AppSettings
import com.devpulse.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class SettingsRepositoryImpl @Inject constructor(
    private val accountStore: AccountStore,
    private val repoDao: RepoDao,
    private val workflowRunDao: WorkflowRunDao
) : SettingsRepository {

    override fun observeSettings(): Flow<AppSettings> = accountStore.settingsFlow

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        accountStore.updateSettings(transform)
    }

    override suspend fun clearOfflineCache() {
        repoDao.clearRepos()
        workflowRunDao.clearRuns()
    }
}
