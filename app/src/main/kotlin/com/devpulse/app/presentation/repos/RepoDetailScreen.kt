package com.devpulse.app.presentation.repos

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.app.updater.ApkInstaller
import com.devpulse.core.theme.LocalDevPulseColors
import com.devpulse.core.theme.MonospaceCodeStyle
import com.devpulse.core.ui.components.EmptyStateView
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.ShimmerLoadingList
import com.devpulse.core.ui.components.VisibilityChip
import com.devpulse.core.ui.components.WorkflowStatusBadge
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.InAppDownloadState
import com.devpulse.domain.model.RepoContentItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoDetailScreen(
    onBack: () -> Unit,
    onOpenCodeEditor: (owner: String, repo: String, branch: String, filePath: String, startLine: Int) -> Unit,
    onOpenRepoSettings: (owner: String, repo: String) -> Unit,
    onOpenRunDetail: (owner: String, repo: String, runId: Long) -> Unit,
    viewModel: RepoDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var showBranchMenu by remember { mutableStateOf(false) }
    var showCreateBranchDialog by remember { mutableStateOf(false) }
    var showCreateReleaseDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "${viewModel.owner}/${viewModel.repoName}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onOpenRepoSettings(viewModel.owner, viewModel.repoName) }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Repo Settings")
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
            when (val repoState = uiState.repoState) {
                is AsyncState.Loading -> ShimmerLoadingList()
                is AsyncState.Error -> ErrorStateView(
                    message = repoState.message,
                    details = repoState.details,
                    onRetry = viewModel::loadAll
                )
                is AsyncState.Empty -> EmptyStateView(repoState.title, repoState.message)
                is AsyncState.Success -> {
                    val repo = repoState.data
                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = { viewModel.loadAll(isPullRefresh = true) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                    if (uiState.isLoadingTab) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    when (val dl = uiState.downloadState) {
                        InAppDownloadState.Idle -> Unit
                        is InAppDownloadState.Downloading -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Downloading ${dl.fileName} (${dl.progressPercent}%)", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    LinearProgressIndicator(
                                        progress = { (dl.progressPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        is InAppDownloadState.Completed -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Downloaded: ${dl.item.fileName} (${dl.item.sizeBytes / 1024} KB)",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = viewModel::dismissDownloadBanner, modifier = Modifier.size(24.dp)) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (dl.item.isApk) {
                                            Button(onClick = { ApkInstaller.installApk(context, dl.item.localPath) }) {
                                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Install APK")
                                            }
                                        } else {
                                            Button(onClick = { ApkInstaller.openOrShareFile(context, dl.item.localPath, dl.item.mimeType) }) {
                                                Text("Open / Share")
                                            }
                                        }
                                        OutlinedButton(onClick = { viewModel.exportToPublicDownloads(dl.item) }) {
                                            Text("Save to Downloads")
                                        }
                                    }
                                }
                            }
                        }
                        is InAppDownloadState.Failed -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(dl.message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = viewModel::dismissDownloadBanner) { Text("Dismiss") }
                                }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VisibilityChip(repo.visibility)
                            Box {
                                AssistChip(
                                    onClick = { showBranchMenu = true },
                                    label = { Text(uiState.selectedBranch) },
                                    leadingIcon = { Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                                DropdownMenu(expanded = showBranchMenu, onDismissRequest = { showBranchMenu = false }) {
                                    uiState.branches.forEach { branch ->
                                        DropdownMenuItem(
                                            text = { Text(branch.name) },
                                            onClick = {
                                                showBranchMenu = false
                                                viewModel.loadBranchData(branch.name)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("+ Create New Branch") },
                                        onClick = {
                                            showBranchMenu = false
                                            showCreateBranchDialog = true
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = viewModel::togglePin) {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = "Pin",
                                    tint = if (repo.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = viewModel::toggleStar) {
                                Icon(
                                    if (repo.isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Star",
                                    tint = if (repo.isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = viewModel::toggleWatch) {
                                Icon(
                                    if (uiState.isWatching) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = if (uiState.isWatching) "Unwatch" else "Watch",
                                    tint = if (uiState.isWatching) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = viewModel::forkRepo) {
                                Icon(Icons.Rounded.CallSplit, contentDescription = "Fork")
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(repo.cloneUrl))
                                viewModel.showSnackbar("Copied clone URL")
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy clone URL")
                            }
                        }

                        if (!repo.description.isNullOrBlank()) {
                            Text(
                                repo.description!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val tabs = listOf("Overview", "Code", "Commits", "Workflows", "Releases")
                    PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                        tabs.forEachIndexed { idx, label ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(label) }
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        StatItem("Stars", repo.starsCount.toString())
                                        StatItem("Forks", repo.forksCount.toString())
                                        StatItem("Issues", repo.openIssuesCount.toString())
                                        StatItem("Watchers", repo.watchersCount.toString())
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { viewModel.downloadSourceArchive("zipball") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Source ZIP", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.downloadSourceArchive("tarball") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Source TAR.GZ", maxLines = 1)
                                    }
                                }
                                Text("README", style = MaterialTheme.typography.titleMedium)
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = uiState.readme.ifBlank { "No README available." },
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        1 -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "/${uiState.currentPath}",
                                        style = MonospaceCodeStyle,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (uiState.currentPath.isNotBlank()) {
                                            OutlinedButton(onClick = {
                                                val parent = uiState.currentPath.substringBeforeLast("/", "")
                                                viewModel.browsePath(parent)
                                            }) {
                                                Text("Up")
                                            }
                                        }
                                        Button(onClick = { showNewFileDialog = true }) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("New File")
                                        }
                                    }
                                }
                                if (uiState.contents.isEmpty()) {
                                    EmptyStateView(
                                        title = "Empty folder",
                                        message = "Create a new file and commit directly to ${uiState.selectedBranch}.",
                                        actionLabel = "Create File",
                                        onAction = { showNewFileDialog = true }
                                    )
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(uiState.contents, key = { it.path }) { item ->
                                            Card(
                                                onClick = {
                                                    if (item.type == RepoContentItem.ContentType.DIR) {
                                                        viewModel.browsePath(item.path)
                                                    } else {
                                                        onOpenCodeEditor(
                                                            viewModel.owner,
                                                            viewModel.repoName,
                                                            uiState.selectedBranch,
                                                            item.path,
                                                            1
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (item.type == RepoContentItem.ContentType.DIR) {
                                                            Icons.Rounded.Folder
                                                        } else {
                                                            Icons.Rounded.Description
                                                        },
                                                        contentDescription = null,
                                                        tint = if (item.type == RepoContentItem.ContentType.DIR) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        }
                                                    )
                                                    Text(item.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                    if (item.type == RepoContentItem.ContentType.FILE) {
                                                        Text("${item.size} B", style = MaterialTheme.typography.labelSmall)
                                                        IconButton(onClick = { viewModel.downloadRepoFile(item) }) {
                                                            Icon(Icons.Rounded.Download, contentDescription = "Download ${item.name}", modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            if (uiState.commits.isEmpty()) {
                                EmptyStateView("No commits", "No commit history found on ${uiState.selectedBranch}.")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(uiState.commits, key = { it.sha }) { commit ->
                                        Card(
                                            onClick = { viewModel.loadCommitDiff(commit.sha) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    commit.message.lineSequence().firstOrNull() ?: "",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 2
                                                )
                                                Text(
                                                    "${commit.authorName} • ${commit.sha.take(7)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            if (uiState.runs.isEmpty()) {
                                EmptyStateView("No Workflow Runs", "Push a .github/workflows/*.yml file to run CI builds.")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(uiState.runs, key = { it.id }) { run ->
                                        Card(
                                            onClick = { onOpenRunDetail(viewModel.owner, viewModel.repoName, run.id) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("#${run.runNumber} ${run.displayTitle}", style = MaterialTheme.typography.titleSmall)
                                                    Text("${run.name} • ${run.branch ?: "main"}", style = MaterialTheme.typography.bodySmall)
                                                }
                                                WorkflowStatusBadge(run.status, run.conclusion)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        4 -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Releases (${uiState.releases.size})", style = MaterialTheme.typography.titleMedium)
                                    Button(onClick = { showCreateReleaseDialog = true }) {
                                        Icon(Icons.Rounded.NewReleases, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Publish Release")
                                    }
                                }
                                if (uiState.releases.isEmpty()) {
                                    EmptyStateView(
                                        title = "No Releases",
                                        message = "Create a tagged GitHub release for this repository.",
                                        actionLabel = "Publish Release",
                                        onAction = { showCreateReleaseDialog = true }
                                    )
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(uiState.releases, key = { it.id }) { rel ->
                                            Card(modifier = Modifier.fillMaxWidth()) {
                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text("${rel.name} (${rel.tagName})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                    if (rel.body.isNotBlank()) {
                                                        Text(rel.body, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                                                    }
                                                    if (rel.assets.isNotEmpty()) {
                                                        Text("Release Assets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                                        rel.assets.forEach { asset ->
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(asset.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                    Text("${(asset.sizeBytes / 1024).coerceAtLeast(1)} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                                }
                                                                OutlinedButton(onClick = { viewModel.downloadReleaseAsset(asset) }) {
                                                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text("Download")
                                                                }
                                                            }
                                                        }
                                                    }
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        AssistChip(
                                                            onClick = { viewModel.downloadSourceArchive("zipball", rel.tagName) },
                                                            label = { Text("Source (zip)") },
                                                            leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                                        )
                                                        AssistChip(
                                                            onClick = { viewModel.downloadSourceArchive("tarball", rel.tagName) },
                                                            label = { Text("Source (tar.gz)") },
                                                            leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp)) }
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
                    } // end inner Column
                    } // end PullToRefreshBox
                }
            }
        }
    }

    uiState.selectedCommitDiff?.let { diffFiles ->
        val devColors = LocalDevPulseColors.current
        ModalBottomSheet(onDismissRequest = viewModel::clearCommitDiff) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Commit Changes (${diffFiles.size} files)", style = MaterialTheme.typography.titleLarge)
                diffFiles.forEach { file ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${file.filename} (+${file.additions} / -${file.deletions})", style = MaterialTheme.typography.titleSmall)
                            file.patch?.let { patch ->
                                Text(
                                    text = patch,
                                    style = MonospaceCodeStyle,
                                    color = devColors.codeLineNumber,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showCreateBranchDialog) {
        var branchName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateBranchDialog = false },
            title = { Text("Create Branch") },
            text = {
                OutlinedTextField(
                    value = branchName,
                    onValueChange = { branchName = it },
                    label = { Text("New branch name (from ${uiState.selectedBranch})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createBranch(branchName)
                        showCreateBranchDialog = false
                    },
                    enabled = branchName.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateBranchDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewFileDialog) {
        var filePath by remember { mutableStateOf(if (uiState.currentPath.isBlank()) "new-file.txt" else "${uiState.currentPath}/new-file.txt") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(
                    value = filePath,
                    onValueChange = { filePath = it },
                    label = { Text("Path relative to repo root") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewFileDialog = false
                        onOpenCodeEditor(viewModel.owner, viewModel.repoName, uiState.selectedBranch, filePath.trim(), 1)
                    },
                    enabled = filePath.isNotBlank()
                ) { Text("Open in Editor") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCreateReleaseDialog) {
        var tag by remember { mutableStateOf("v1.0.0") }
        var title by remember { mutableStateOf("v1.0.0") }
        var body by remember { mutableStateOf("") }
        var prerelease by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateReleaseDialog = false },
            title = { Text("Publish GitHub Release") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Tag (e.g. v1.0.1)") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Release Title") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Release Notes") }, maxLines = 4)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pre-release")
                        Switch(checked = prerelease, onCheckedChange = { prerelease = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createRelease(tag, title, body, prerelease)
                        showCreateReleaseDialog = false
                    },
                    enabled = tag.isNotBlank()
                ) { Text("Publish") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateReleaseDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
