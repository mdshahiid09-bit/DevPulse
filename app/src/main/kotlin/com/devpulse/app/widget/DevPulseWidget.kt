package com.devpulse.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.devpulse.app.MainActivity
import com.devpulse.domain.repository.SettingsRepository
import com.devpulse.domain.repository.WorkflowRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun workflowRepository(): WorkflowRepository
    fun settingsRepository(): SettingsRepository
}

class DevPulseWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val settings = runCatching { entryPoint.settingsRepository().observeSettings().first() }.getOrNull()
        val cachedRuns = runCatching { entryPoint.workflowRepository().observeCachedRuns().first() }.getOrDefault(emptyList())

        val pinnedRepo = settings?.pinnedWidgetRepoFullName
        val latestRun = if (!pinnedRepo.isNullOrBlank()) {
            cachedRuns.firstOrNull { it.repoFullName == pinnedRepo }
        } else {
            cachedRuns.firstOrNull()
        }

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.surface)
                        .clickable(actionStartActivity<MainActivity>())
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "DevPulse CI",
                            style = TextStyle(
                                color = GlanceTheme.colors.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        )
                    }
                    Spacer(GlanceModifier.height(6.dp))
                    if (latestRun != null) {
                        Text(
                            text = latestRun.repoFullName,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.height(4.dp))
                        val statusLabel = when {
                            latestRun.status == "in_progress" -> "Running"
                            latestRun.conclusion == "success" -> "Passing"
                            latestRun.conclusion == "failure" -> "Failed"
                            else -> latestRun.conclusion ?: latestRun.status
                        }
                        Text(
                            text = "${latestRun.name} #${latestRun.runNumber} • $statusLabel",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 12.sp
                            ),
                            maxLines = 2
                        )
                    } else {
                        Text(
                            text = "Open DevPulse to sync workflows",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

class DevPulseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DevPulseWidget()
}
