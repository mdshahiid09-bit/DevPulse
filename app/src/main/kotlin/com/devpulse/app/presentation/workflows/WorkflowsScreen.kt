package com.devpulse.app.presentation.workflows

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.core.ui.components.EmptyStateView
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.OfflineBanner
import com.devpulse.core.ui.components.ShimmerLoadingList
import com.devpulse.core.ui.components.WorkflowStatusBadge
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.DispatchInputType
import com.devpulse.domain.model.WorkflowDefinition
import com.devpulse.domain.model.WorkflowDispatchInput
import com.devpulse.domain.model.WorkflowStatusFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkflowsScreen(
    onOpenRunDetail: (String, String, Long) -> Unit,
    viewModel: WorkflowsViewModel = hiltViewModel()
) {
    val runsState by viewModel.runsState.collectAsStateWithLifecycle()
    val options by viewModel.options.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRepoDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(options.snackbarMessage) {
        options.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Actions & CI/CD") },
                actions = {
                    FilterChip(
                        selected = options.autoRefresh,
                        onClick = { viewModel.toggleAutoRefresh(!options.autoRefresh) },
                        label = { Text("Live 10s") },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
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
                isFromCache = (runsState as? AsyncState.Success)?.isFromCache == true
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    AssistChip(
                        onClick = { showRepoDropdown = true },
                        label = { Text(options.selectedRepo?.fullName ?: "All Repositories") },
                        trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) }
                    )
                    DropdownMenu(expanded = showRepoDropdown, onDismissRequest = { showRepoDropdown = false }) {
                        DropdownMenuItem(
                            text = { Text("All Repositories") },
                            onClick = {
                                showRepoDropdown = false
                                viewModel.selectRepo(null)
                            }
                        )
                        options.repos.forEach { repo ->
                            DropdownMenuItem(
                                text = { Text(repo.fullName) },
                                onClick = {
                                    showRepoDropdown = false
                                    viewModel.selectRepo(repo)
                                }
                            )
                        }
                    }
                }
            }

            if (options.workflows.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(options.workflows, key = { it.id }) { wf ->
                        AssistChip(
                            onClick = { viewModel.openDispatchSheet(wf) },
                            label = { Text("Run: ${wf.name}") },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(WorkflowStatusFilter.entries) { filter ->
                    FilterChip(
                        selected = options.statusFilter == filter,
                        onClick = { viewModel.selectFilter(filter) },
                        label = { Text(filter.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            when (val current = runsState) {
                is AsyncState.Loading -> ShimmerLoadingList()
                is AsyncState.Error -> ErrorStateView(
                    message = current.message,
                    details = current.details,
                    isOffline = current.isOffline,
                    onRetry = viewModel::refresh
                )
                is AsyncState.Empty -> EmptyStateView(current.title, current.message)
                is AsyncState.Success -> {
                    PullToRefreshBox(
                        isRefreshing = current.isRefreshing,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(current.data, key = { it.id }) { run ->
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
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                "${run.repoFullName} • #${run.runNumber}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                run.displayTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${run.name} • ${run.branch ?: "main"} • ${run.event}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        WorkflowStatusBadge(run.status, run.conclusion)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    options.dispatchTarget?.let { workflow ->
        DispatchWorkflowBottomSheet(
            workflow = workflow,
            defaultBranch = options.selectedRepo?.defaultBranch ?: "main",
            inputs = options.dispatchInputs,
            isTriggering = options.isTriggering,
            onDismiss = viewModel::dismissDispatchSheet,
            onTrigger = viewModel::triggerDispatch
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DispatchWorkflowBottomSheet(
    workflow: WorkflowDefinition,
    defaultBranch: String,
    inputs: List<WorkflowDispatchInput>,
    isTriggering: Boolean,
    onDismiss: () -> Unit,
    onTrigger: (String, Map<String, String>) -> Unit
) {
    var branchRef by remember(defaultBranch) { mutableStateOf(defaultBranch) }
    val values = remember(inputs) {
        mutableStateMapOf<String, String>().apply {
            inputs.forEach { put(it.name, it.defaultValue) }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Trigger: ${workflow.name}", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = branchRef,
                onValueChange = { branchRef = it },
                label = { Text("Branch or Tag (ref)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            inputs.forEach { input ->
                when (input.type) {
                    DispatchInputType.BOOLEAN -> {
                        val checked = values[input.name]?.equals("true", ignoreCase = true) == true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(input.name, style = MaterialTheme.typography.titleSmall)
                                Text(input.description, style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(
                                checked = checked,
                                onCheckedChange = { values[input.name] = it.toString() }
                            )
                        }
                    }
                    DispatchInputType.CHOICE -> {
                        Text("${input.name} (${input.description})", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(input.options) { opt ->
                                FilterChip(
                                    selected = values[input.name] == opt,
                                    onClick = { values[input.name] = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }
                    }
                    else -> {
                        OutlinedTextField(
                            value = values[input.name] ?: "",
                            onValueChange = { values[input.name] = it },
                            label = { Text("${input.name}${if (input.required) " *" else ""}") },
                            supportingText = { Text(input.description) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Button(
                onClick = { onTrigger(branchRef, values.toMap()) },
                enabled = !isTriggering && branchRef.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isTriggering) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Run Workflow")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
