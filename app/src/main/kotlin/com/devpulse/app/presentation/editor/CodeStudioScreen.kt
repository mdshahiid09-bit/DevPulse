package com.devpulse.app.presentation.editor

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.core.theme.MonospaceCodeStyle
import com.devpulse.core.ui.components.ConfirmDangerDialog
import com.devpulse.core.ui.components.EmptyStateView
import com.devpulse.domain.model.GitOperationProgress
import com.devpulse.domain.model.LocalGitWorkspace
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeStudioScreen(
    onOpenMenu: (() -> Unit)? = null,
    onOpenLocalEditor: (workspaceId: String, filePath: String) -> Unit,
    onOpenRemoteRepo: (owner: String, repo: String) -> Unit,
    viewModel: CodeStudioViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCloneSheet by remember { mutableStateOf(false) }
    var showInitDialog by remember { mutableStateOf(false) }
    var pendingDeleteWs by remember { mutableStateOf<LocalGitWorkspace?>(null) }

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
                title = { Text("Code Studio & Git") },
                navigationIcon = {
                    if (onOpenMenu != null) {
                        IconButton(onClick = onOpenMenu) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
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
            (uiState.cloneProgress as? GitOperationProgress.InProgress)?.let { prog ->
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("${prog.task} (${prog.percent}%)", style = MaterialTheme.typography.labelMedium)
                    LinearProgressIndicator(
                        progress = { prog.percent / 100f },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = { showCloneSheet = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clone Repo", maxLines = 1)
                }
                OutlinedButton(onClick = { showInitDialog = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Git Init", maxLines = 1)
                }
            }

            if (uiState.workspaces.isEmpty()) {
                EmptyStateView(
                    title = "No Local Git Workspaces",
                    message = "Clone a GitHub repository or initialize a local Git repository to edit multiple files offline, stage, commit, branch, merge, and push with JGit.",
                    icon = Icons.Rounded.Code,
                    actionLabel = "Clone a Repository",
                    onAction = { showCloneSheet = true }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.workspaces, key = { it.id }) { ws ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ws.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "Branch: ${ws.currentBranch} • ${ws.changedFilesCount} local change(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { pendingDeleteWs = ws }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete Workspace", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val firstFile = viewModel.firstEditableFile(ws)
                                                onOpenLocalEditor(ws.id, firstFile)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Editor")
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.openGitControl(ws) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Git Controls")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCloneSheet) {
        ModalBottomSheet(onDismissRequest = { showCloneSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Clone Repository to Device", style = MaterialTheme.typography.titleLarge)
                LazyColumn(modifier = Modifier.height(360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.remoteRepos, key = { it.id }) { repo ->
                        Card(
                            onClick = {
                                showCloneSheet = false
                                viewModel.cloneRepo(repo)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(repo.fullName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Default: ${repo.defaultBranch}", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { onOpenRemoteRepo(repo.ownerLogin, repo.name) }) {
                                    Text("Browse")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInitDialog) {
        var repoName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showInitDialog = false },
            title = { Text("Initialize Local Git Repo") },
            text = {
                OutlinedTextField(
                    value = repoName,
                    onValueChange = { repoName = it },
                    label = { Text("Workspace name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.initLocalRepo(repoName)
                        showInitDialog = false
                    },
                    enabled = repoName.isNotBlank()
                ) { Text("Init") }
            },
            dismissButton = {
                TextButton(onClick = { showInitDialog = false }) { Text("Cancel") }
            }
        )
    }

    uiState.selectedWorkspace?.let { ws ->
        var commitMsg by remember { mutableStateOf("") }
        var newBranchName by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = viewModel::closeGitControl) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("${ws.name} (${uiState.status?.branch ?: ws.currentBranch})", style = MaterialTheme.typography.titleLarge)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = viewModel::fetch, enabled = !uiState.isBusy, modifier = Modifier.weight(1f)) {
                        Text("Fetch")
                    }
                    OutlinedButton(onClick = viewModel::pull, enabled = !uiState.isBusy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pull")
                    }
                    Button(onClick = viewModel::push, enabled = !uiState.isBusy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Push")
                    }
                }

                val status = uiState.status
                if (status != null) {
                    Text("Working Tree", style = MaterialTheme.typography.titleMedium)
                    if (!status.hasChanges) {
                        Text("Clean working tree — nothing to commit.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Button(onClick = viewModel::stageAll) { Text("Stage All Changes") }
                        status.conflicting.forEach { file ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("CONFLICT: $file", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { viewModel.resolveConflict(file, useOurs = true) }) { Text("Use Ours") }
                                        OutlinedButton(onClick = { viewModel.resolveConflict(file, useOurs = false) }) { Text("Use Theirs") }
                                    }
                                }
                            }
                        }
                        status.staged.forEach { file ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Staged: $file", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.unstageFile(file) }) { Text("Unstage") }
                            }
                        }
                        (status.modified + status.untracked).forEach { file ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Modified: $file", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.stageFile(file) }) { Text("Stage") }
                            }
                        }
                        OutlinedTextField(
                            value = commitMsg,
                            onValueChange = { commitMsg = it },
                            label = { Text("Commit message") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                viewModel.commit(commitMsg)
                                commitMsg = ""
                            },
                            enabled = commitMsg.isNotBlank() && status.staged.isNotEmpty() && !uiState.isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Commit Staged") }
                    }
                }

                Text("Branches (${uiState.branches.size})", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newBranchName,
                        onValueChange = { newBranchName = it },
                        label = { Text("New branch") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            viewModel.createBranch(newBranchName)
                            newBranchName = ""
                        },
                        enabled = newBranchName.isNotBlank()
                    ) { Text("Create") }
                }
                uiState.branches.forEach { b ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(b, fontWeight = if (b == status?.branch) FontWeight.Bold else FontWeight.Normal)
                        if (b != status?.branch) {
                            Row {
                                TextButton(onClick = { viewModel.checkoutBranch(b) }) { Text("Checkout") }
                                TextButton(onClick = { viewModel.mergeBranch(b) }) { Text("Merge") }
                            }
                        }
                    }
                }

                if (uiState.workingDiff.isNotBlank()) {
                    Text("Unstaged Diff", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = uiState.workingDiff,
                        style = MonospaceCodeStyle,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    )
                }

                if (uiState.commits.isNotEmpty()) {
                    Text("Commit History", style = MaterialTheme.typography.titleMedium)
                    uiState.commits.take(10).forEach { c ->
                        Text("${c.shortSha} • ${c.message} (${c.authorName})", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    pendingDeleteWs?.let { ws ->
        ConfirmDangerDialog(
            title = "Delete Local Workspace?",
            message = "This will delete '${ws.name}' and all uncommitted local changes from your phone.",
            confirmLabel = "Delete Workspace",
            onDismiss = { pendingDeleteWs = null },
            onConfirm = {
                pendingDeleteWs = null
                viewModel.deleteWorkspace(ws)
            }
        )
    }
}
