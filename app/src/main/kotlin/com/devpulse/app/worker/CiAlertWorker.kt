package com.devpulse.app.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.devpulse.app.MainActivity
import com.devpulse.app.R
import com.devpulse.data.local.AccountStore
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.SettingsRepository
import com.devpulse.domain.repository.WorkflowRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class CiAlertWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val authRepository: AuthRepository,
    private val repoRepository: RepoRepository,
    private val workflowRepository: WorkflowRepository,
    private val settingsRepository: SettingsRepository,
    private val accountStore: AccountStore
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = settingsRepository.observeSettings().first()
        if (!settings.ciAlertsEnabled) return Result.success()

        authRepository.observeActiveAccount().first() ?: return Result.success()
        val repos = repoRepository.fetchRepositories(perPage = 10).getOrNull() ?: return Result.retry()
        val runs = workflowRepository.getAllRecentRuns(repos).getOrNull() ?: return Result.retry()

        val alreadyNotified = accountStore.getNotifiedRunIds()
        val failedRun = runs.firstOrNull { it.conclusion == "failure" && it.id !in alreadyNotified }
        if (failedRun != null) {
            postFailureNotification(
                title = "Build failed: ${failedRun.repoFullName}",
                body = "${failedRun.name} #${failedRun.runNumber} failed on ${failedRun.branch ?: "main"}"
            )
            accountStore.markRunIdNotified(failedRun.id)
        }
        return Result.success()
    }

    private fun postFailureNotification(title: String, body: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "devpulse_ci_alerts"
        const val WORK_NAME = "devpulse_ci_polling"
        const val NOTIFICATION_ID = 1001
    }
}
