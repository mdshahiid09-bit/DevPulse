package com.devpulse.app.presentation.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.devpulse.app.updater.ApkInstaller
import com.devpulse.core.ui.components.EmptyStateView
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.LanguageDotChip
import com.devpulse.core.ui.components.OfflineBanner
import com.devpulse.core.ui.components.RateLimitBanner
import com.devpulse.core.ui.components.ShimmerLoadingList
import com.devpulse.core.ui.components.VisibilityChip
import com.devpulse.core.ui.components.WorkflowStatusBadge
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.UpdateDownloadState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenAuth: () -> Unit,
    onOpenRepos: () -> Unit,
    onOpenRepoDetail: (String, String) -> Unit,
    onOpenWorkflows: () -> Unit,
    onOpenRunDetail: (String, String, Long) -> Unit,
    onOpenInbox: () -> Unit,
    onOpenCodeStudio: () -> Unit = {},
    onOpenBuildStudio: () -> Unit = {},
    onOpenGists: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val rateLimit by viewModel.rateLimit.collectAsStateWithLifecycle()
    val updateInfo by viewModel.updateInfo.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("DevPulse") },
                actions = {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Rounded.Search, contentDescription = "Developer Search")
                    }
                    IconButton(onClick = onOpenAuth) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch Account")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OfflineBanner(
                isOnline = isOnline,
                isFromCache = (state as? AsyncState.Success)?.isFromCache == true
            )
            RateLimitBanner(rateLimit = rateLimit)

            when (val current = state) {
                is AsyncState.Loading -> ShimmerLoadingList()
                is AsyncState.Error -> ErrorStateView(
                    message = current.message,
                    details = current.details,
                    isOffline = current.isOffline,
                    onRetry = { viewModel.refresh() }
                )
                is AsyncState.Empty -> EmptyStateView(
                    title = current.title,
                    message = current.message,
                    actionLabel = current.actionLabel,
                    onAction = { viewModel.refresh() }
                )
                is AsyncState.Success -> {
                    val data = current.data
                    PullToRefreshBox(
                        isRefreshing = current.isRefreshing,
                        onRefresh = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            updateInfo?.let { upd ->
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                                                Text(
                                                    "Update Available: ${upd.latestVersion}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                upd.changelog,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            when (val dl = downloadState) {
                                                is UpdateDownloadState.Downloading -> {
                                                    LinearProgressIndicator(
                                                        progress = { dl.progressPercent / 100f },
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Text("Downloading ${dl.progressPercent}%", style = MaterialTheme.typography.labelSmall)
                                                }
                                                is UpdateDownloadState.ReadyToInstall -> {
                                                    Button(onClick = { ApkInstaller.installApk(context, dl.localApkPath) }) {
                                                        Text("Install ${upd.latestVersion}")
                                                    }
                                                }
                                                is UpdateDownloadState.Failed -> {
                                                    Text(dl.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                                    Button(onClick = { viewModel.downloadUpdate() }) {
                                                        Text("Retry Download")
                                                    }
                                                }
                                                UpdateDownloadState.Idle -> {
                                                    if (upd.apkDownloadUrl != null) {
                                                        Button(onClick = { viewModel.downloadUpdate() }) {
                                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Download & Install")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AsyncImage(
                                            model = data.account.avatarUrl,
                                            contentDescription = data.account.login,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = data.account.name ?: "@${data.account.login}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "@${data.account.login} • ${data.account.publicRepos} public • ${data.account.totalPrivateRepos} private • ${data.account.followers} followers",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        AssistChip(
                                            onClick = onOpenRepos,
                                            label = { Text("Manage & Create Repos") },
                                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = onOpenCodeStudio,
                                            label = { Text("Code Studio") },
                                            leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = onOpenBuildStudio,
                                            label = { Text("APK Build Studio") },
                                            leadingIcon = { Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = onOpenWorkflows,
                                            label = { Text("Actions & Logs") },
                                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = onOpenInbox,
                                            label = { Text("Open PRs (${data.openPrs.size})") },
                                            leadingIcon = { Icon(Icons.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = onOpenGists,
                                            label = { Text("Gists") },
                                            leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                        )
                                    }
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Quick Repositories", style = MaterialTheme.typography.titleMedium)
                                    TextButton(onClick = onOpenRepos) {
                                        Text("See all")
                                    }
                                }
                            }

                            item {
                                if (data.pinnedRepos.isEmpty()) {
                                    Text("No repositories synced yet.", style = MaterialTheme.typography.bodyMedium)
                                } else {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(data.pinnedRepos, key = { it.id }) { repo ->
                                            Card(
                                                onClick = { onOpenRepoDetail(repo.ownerLogin, repo.name) },
                                                modifier = Modifier.widthIn(min = 210.dp, max = 260.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            repo.name,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        VisibilityChip(repo.visibility)
                                                    }
                                                    Text(
                                                        repo.description ?: "No description",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.height(34.dp)
                                                    )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        repo.language?.let { LanguageDotChip(it) }
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                                                            Spacer(Modifier.width(2.dp))
                                                            Text(repo.starsCount.toString(), style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Recent Workflow Builds", style = MaterialTheme.typography.titleMedium)
                                    TextButton(onClick = onOpenWorkflows) {
                                        Text("All runs")
                                    }
                                }
                            }

                            if (data.recentRuns.isEmpty()) {
                                item {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            "No recent GitHub Actions runs found across your repositories.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            } else {
                                items(data.recentRuns, key = { it.id }) { run ->
                                    val parts = run.repoFullName.split("/")
                                    Card(
                                        onClick = {
                                            if (parts.size == 2) onOpenRunDetail(parts[0], parts[1], run.id)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    "${run.repoFullName} • #${run.runNumber}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    run.displayTitle,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${run.name} (${run.branch ?: "main"})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            WorkflowStatusBadge(run.status, run.conclusion)
                                        }
                                    }
                                }
                            }

                            if (data.activities.isNotEmpty()) {
                                item {
                                    Text("Recent Developer Activity", style = MaterialTheme.typography.titleMedium)
                                }
                                items(data.activities, key = { it.id }) { event ->
                                    val parts = event.repoName.split("/")
                                    Card(
                                        onClick = {
                                            if (parts.size == 2) onOpenRepoDetail(parts[0], parts[1])
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    "${event.actorLogin} • ${event.type.removeSuffix("Event")}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    event.repoName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (event.summary.isNotBlank()) {
                                                    Text(
                                                        event.summary,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
