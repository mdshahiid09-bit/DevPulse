package com.devpulse.app.presentation.workflows

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.core.ui.components.BuildErrorSummaryCard
import com.devpulse.core.ui.components.BuildLogLineRow
import com.devpulse.core.ui.components.ConfirmDangerDialog
import com.devpulse.core.ui.components.EmptyStateView
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.ShimmerLoadingList
import com.devpulse.core.ui.components.WorkflowStatusBadge
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.BuildLogSeverity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunDetailScreen(
    onBack: () -> Unit,
    onFixFileInEditor: (owner: String, repo: String, filePath: String, line: Int) -> Unit,
    viewModel: RunDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showCancelConfirm by remember { mutableStateOf(false) }
    var showDeleteLogsConfirm by remember { mutableStateOf(false) }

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
                title = { Text("Run #${viewModel.runId}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::loadRun) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = { viewModel.rerun(failedOnly = true) }) {
                        Icon(Icons.Rounded.Replay, contentDescription = "Re-run failed jobs")
                    }
                    IconButton(onClick = { showCancelConfirm = true }) {
                        Icon(Icons.Rounded.Cancel, contentDescription = "Cancel run")
                    }
                    IconButton(onClick = { showDeleteLogsConfirm = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete logs")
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
            when (val jobsState = uiState.jobsState) {
                is AsyncState.Loading -> ShimmerLoadingList()
                is AsyncState.Error -> ErrorStateView(
                    message = jobsState.message,
                    details = jobsState.details,
                    onRetry = viewModel::loadRun
                )
                is AsyncState.Empty -> EmptyStateView(jobsState.title, jobsState.message)
                is AsyncState.Success -> {
                    val jobs = jobsState.data
                    val selectedJob = jobs.firstOrNull { it.id == uiState.selectedJobId } ?: jobs.first()
                    val analysis = uiState.logAnalysis
                    val filteredLines = remember(analysis, uiState.logSearchQuery, uiState.showErrorsOnly) {
                        val base = analysis?.lines.orEmpty()
                        base.filter { line ->
                            val matchesErr = !uiState.showErrorsOnly ||
                                line.severity == BuildLogSeverity.ERROR ||
                                line.severity == BuildLogSeverity.STEP_FAIL ||
                                line.severity == BuildLogSeverity.WARNING
                            val matchesQ = uiState.logSearchQuery.isBlank() ||
                                line.cleanText.contains(uiState.logSearchQuery, ignoreCase = true)
                            matchesErr && matchesQ
                        }
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(jobs, key = { it.id }) { job ->
                                    FilterChip(
                                        selected = job.id == selectedJob.id,
                                        onClick = { viewModel.loadJobLogs(job.id) },
                                        label = { Text(job.name) }
                                    )
                                }
                            }
                        }

                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(selectedJob.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        WorkflowStatusBadge(selectedJob.status, selectedJob.conclusion)
                                    }
                                    selectedJob.steps.forEach { step ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "${step.number}. ${step.name}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            WorkflowStatusBadge(step.status, step.conclusion)
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.artifacts.isNotEmpty()) {
                            item {
                                Text("Artifacts", style = MaterialTheme.typography.titleSmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(uiState.artifacts, key = { it.id }) { art ->
                                        AssistChip(
                                            onClick = {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(art.archiveDownloadUrl)))
                                            },
                                            label = { Text("${art.name} (${art.sizeInBytes / 1024} KB)") },
                                            leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.isLoadingLogs) {
                            item {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text("Downloading & scanning build logs for errors...", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        uiState.logError?.let { err ->
                            item {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Text(err, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
                                }
                            }
                        }

                        if (analysis != null) {
                            item {
                                BuildErrorSummaryCard(
                                    analysis = analysis,
                                    onJumpToFirstError = {
                                        val firstErrLineNum = analysis.errors.firstOrNull()?.logLineNumber ?: return@BuildErrorSummaryCard
                                        val idx = filteredLines.indexOfFirst { it.lineNumber == firstErrLineNum }
                                        if (idx >= 0) {
                                            scope.launch { listState.animateScrollToItem(idx + 5) }
                                        }
                                    },
                                    onOpenFileAtLine = { path, line ->
                                        onFixFileInEditor(viewModel.owner, viewModel.repo, path, line)
                                    }
                                )
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = uiState.logSearchQuery,
                                        onValueChange = viewModel::onLogSearchChange,
                                        placeholder = { Text("Search logs...") },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = uiState.showErrorsOnly,
                                        onClick = viewModel::toggleErrorsOnly,
                                        label = { Text("Errors") },
                                        leadingIcon = { Icon(Icons.Rounded.ErrorOutline, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    )
                                    IconButton(onClick = {
                                        val full = analysis.lines.joinToString("\n") { it.cleanText }
                                        clipboard.setText(AnnotatedString(full))
                                        scope.launch { snackbarHostState.showSnackbar("Build logs copied") }
                                    }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Logs")
                                    }
                                }
                            }

                            items(filteredLines, key = { it.lineNumber }) { logLine ->
                                BuildLogLineRow(
                                    line = logLine,
                                    isHighlighted = false,
                                    onOpenFile = { path, line ->
                                        onFixFileInEditor(viewModel.owner, viewModel.repo, path, line)
                                    }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }

    if (showCancelConfirm) {
        ConfirmDangerDialog(
            title = "Cancel Workflow Run?",
            message = "Stop running jobs for run #${viewModel.runId}?",
            confirmLabel = "Cancel Run",
            onDismiss = { showCancelConfirm = false },
            onConfirm = {
                showCancelConfirm = false
                viewModel.cancelRun()
            }
        )
    }

    if (showDeleteLogsConfirm) {
        ConfirmDangerDialog(
            title = "Delete Run Logs?",
            message = "Permanently delete logs for run #${viewModel.runId} from GitHub?",
            confirmLabel = "Delete Logs",
            onDismiss = { showDeleteLogsConfirm = false },
            onConfirm = {
                showDeleteLogsConfirm = false
                viewModel.deleteLogs()
            }
        )
    }
}
