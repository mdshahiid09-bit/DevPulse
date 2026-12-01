package com.devpulse.app.presentation.inbox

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.devpulse.core.theme.MonospaceCodeStyle
import com.devpulse.core.ui.components.ConfirmDangerDialog
import com.devpulse.core.ui.components.EmptyStateView
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.OfflineBanner
import com.devpulse.core.ui.components.ShimmerLoadingList
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.InboxTab
import com.devpulse.domain.model.PullRequestMergeMethod
import com.devpulse.domain.model.PullRequestReviewEvent
import com.devpulse.domain.model.Repository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    viewModel: InboxViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRepoDropdown by remember { mutableStateOf(false) }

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
                title = { Text("PRs, Issues & Inbox") },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        floatingActionButton = {
            if (uiState.selectedTab != InboxTab.NOTIFICATIONS && uiState.repos.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (uiState.selectedTab == InboxTab.PULL_REQUESTS) {
                            viewModel.setCreatePrVisible(true)
                        } else {
                            viewModel.setCreateIssueVisible(true)
                        }
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = {
                        Text(if (uiState.selectedTab == InboxTab.PULL_REQUESTS) "New PR" else "New Issue")
                    }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OfflineBanner(isOnline = isOnline)

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                InboxTab.entries.forEachIndexed { idx, tab ->
                    val label = when (tab) {
                        InboxTab.PULL_REQUESTS -> "PRs"
                        InboxTab.ISSUES -> "Issues"
                        InboxTab.NOTIFICATIONS -> "Inbox"
                    }
                    SegmentedButton(
                        selected = uiState.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(idx, InboxTab.entries.size)
                    ) {
                        Text(label)
                    }
                }
            }

            if (uiState.selectedTab != InboxTab.NOTIFICATIONS) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    AssistChip(
                        onClick = { showRepoDropdown = true },
                        label = { Text(uiState.selectedRepo?.fullName ?: "My Open Items") },
                        trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) }
                    )
                    DropdownMenu(expanded = showRepoDropdown, onDismissRequest = { showRepoDropdown = false }) {
                        DropdownMenuItem(
                            text = { Text("My Open Items") },
                            onClick = {
                                showRepoDropdown = false
                                viewModel.selectRepo(null)
                            }
                        )
                        uiState.repos.forEach { repo ->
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

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { viewModel.refresh(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize()
            ) {
            when (uiState.selectedTab) {
                InboxTab.PULL_REQUESTS -> {
                    when (val state = uiState.prsState) {
                        is AsyncState.Loading -> ShimmerLoadingList()
                        is AsyncState.Error -> ErrorStateView(state.message, state.details, state.isOffline, viewModel::refresh)
                        is AsyncState.Empty -> EmptyStateView(state.title, state.message)
                        is AsyncState.Success -> {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.data, key = { it.id }) { pr ->
                                    Card(
                                        onClick = { viewModel.openPrDetail(pr) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("${pr.repoFullName} #${pr.number}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(pr.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text("by @${pr.authorLogin} • ${pr.state}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                InboxTab.ISSUES -> {
                    when (val state = uiState.issuesState) {
                        is AsyncState.Loading -> ShimmerLoadingList()
                        is AsyncState.Error -> ErrorStateView(state.message, state.details, state.isOffline, viewModel::refresh)
                        is AsyncState.Empty -> EmptyStateView(state.title, state.message)
                        is AsyncState.Success -> {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.data, key = { it.id }) { issue ->
                                    Card(
                                        onClick = { viewModel.openIssueDetail(issue) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("${issue.repoFullName} #${issue.number}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                            Text(issue.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text("by @${issue.authorLogin} • ${issue.commentsCount} comments", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                InboxTab.NOTIFICATIONS -> {
                    when (val state = uiState.notificationsState) {
                        is AsyncState.Loading -> ShimmerLoadingList()
                        is AsyncState.Error -> ErrorStateView(state.message, state.details, state.isOffline, viewModel::refresh)
                        is AsyncState.Empty -> EmptyStateView(state.title, state.message)
                        is AsyncState.Success -> {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.data, key = { it.id }) { item ->
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${item.repoFullName} • ${item.subjectType}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                                Text("Reason: ${item.reason}", style = MaterialTheme.typography.bodySmall)
                                            }
                                            IconButton(onClick = { viewModel.markNotificationRead(item.id) }) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Mark Read")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            } // end PullToRefreshBox
        }
    }

    uiState.activePr?.let { pr ->
        var reviewBody by remember { mutableStateOf("") }
        var mergeMethod by remember { mutableStateOf(PullRequestMergeMethod.SQUASH) }
        var showClosePrConfirm by remember { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = viewModel::closePrDetail) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("${pr.repoFullName} #${pr.number}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(pr.title, style = MaterialTheme.typography.titleLarge)
                if (pr.body.isNotBlank()) Text(pr.body, style = MaterialTheme.typography.bodyMedium)

                if (uiState.isLoadingDetail) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Text("Changed Files (${uiState.activePrFiles.size})", style = MaterialTheme.typography.titleMedium)
                uiState.activePrFiles.forEach { file ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${file.filename} (+${file.additions}/-${file.deletions})", style = MaterialTheme.typography.labelLarge)
                            file.patch?.let { patch ->
                                Text(patch, style = MonospaceCodeStyle, modifier = Modifier.horizontalScroll(rememberScrollState()))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reviewBody,
                    onValueChange = { reviewBody = it },
                    label = { Text("Review Comment") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.reviewPr(PullRequestReviewEvent.APPROVE, reviewBody) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Approve") }
                    OutlinedButton(
                        onClick = { viewModel.reviewPr(PullRequestReviewEvent.COMMENT, reviewBody) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Comment") }
                }

                Text("Merge Strategy", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PullRequestMergeMethod.entries.forEachIndexed { idx, method ->
                        SegmentedButton(
                            selected = mergeMethod == method,
                            onClick = { mergeMethod = method },
                            shape = SegmentedButtonDefaults.itemShape(idx, PullRequestMergeMethod.entries.size)
                        ) {
                            Text(method.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    }
                }
                Button(
                    onClick = { viewModel.mergePr(mergeMethod) },
                    enabled = !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Merge Pull Request")
                }
                OutlinedButton(
                    onClick = { showClosePrConfirm = true },
                    enabled = !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (pr.state == "open") "Close Pull Request" else "Reopen Pull Request")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
        if (showClosePrConfirm) {
            ConfirmDangerDialog(
                title = "${if (pr.state == "open") "Close" else "Reopen"} PR #${pr.number}?",
                message = "Are you sure you want to ${if (pr.state == "open") "close" else "reopen"} ${pr.title}?",
                confirmLabel = if (pr.state == "open") "Close PR" else "Reopen PR",
                onDismiss = { showClosePrConfirm = false },
                onConfirm = {
                    showClosePrConfirm = false
                    viewModel.closePullRequest(pr)
                }
            )
        }
    }

    uiState.activeIssue?.let { issue ->
        var commentText by remember { mutableStateOf("") }
        var showCloseIssueConfirm by remember { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = viewModel::closeIssueDetail) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${issue.repoFullName} #${issue.number} (${issue.state})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(issue.title, style = MaterialTheme.typography.titleLarge)
                if (issue.body.isNotBlank()) Text(issue.body, style = MaterialTheme.typography.bodyMedium)
                if (uiState.isLoadingDetail) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                OutlinedButton(onClick = {
                    if (issue.state == "open") showCloseIssueConfirm = true else viewModel.toggleIssueState()
                }) {
                    Text(if (issue.state == "open") "Close Issue" else "Reopen Issue")
                }
                if (showCloseIssueConfirm) {
                    ConfirmDangerDialog(
                        title = "Close Issue #${issue.number}?",
                        message = "Are you sure you want to close ${issue.title}?",
                        confirmLabel = "Close Issue",
                        onDismiss = { showCloseIssueConfirm = false },
                        onConfirm = {
                            showCloseIssueConfirm = false
                            viewModel.toggleIssueState()
                        }
                    )
                }

                Text("Comments (${uiState.activeIssueComments.size})", style = MaterialTheme.typography.titleMedium)
                uiState.activeIssueComments.forEach { c ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("@${c.authorLogin}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(c.body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text("Add a comment") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        viewModel.addIssueComment(commentText)
                        commentText = ""
                    },
                    enabled = commentText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Post Comment") }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (uiState.showCreatePrSheet) {
        val defaultRepo = uiState.selectedRepo ?: uiState.repos.firstOrNull()
        if (defaultRepo != null) {
            CreatePrSheet(
                repo = defaultRepo,
                onDismiss = { viewModel.setCreatePrVisible(false) },
                onCreate = { title, body, head, base, draft ->
                    viewModel.createPr(defaultRepo, title, body, head, base, draft)
                }
            )
        }
    }

    if (uiState.showCreateIssueSheet) {
        val defaultRepo = uiState.selectedRepo ?: uiState.repos.firstOrNull()
        if (defaultRepo != null) {
            CreateIssueSheet(
                repo = defaultRepo,
                onDismiss = { viewModel.setCreateIssueVisible(false) },
                onCreate = { title, body, labels ->
                    viewModel.createIssue(defaultRepo, title, body, labels)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePrSheet(
    repo: Repository,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var head by remember { mutableStateOf("") }
    var base by remember { mutableStateOf(repo.defaultBranch) }
    var draft by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Create Pull Request in ${repo.fullName}", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("PR Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = head, onValueChange = { head = it }, label = { Text("Compare Branch (head) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = base, onValueChange = { base = it }, label = { Text("Base Branch") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Description") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Create as Draft PR")
                Switch(checked = draft, onCheckedChange = { draft = it })
            }
            Button(
                onClick = { onCreate(title, body, head, base, draft) },
                enabled = title.isNotBlank() && head.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Create Pull Request") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateIssueSheet(
    repo: Repository,
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var labels by remember { mutableStateOf("bug") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("New Issue in ${repo.fullName}", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Issue Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Description") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = labels, onValueChange = { labels = it }, label = { Text("Labels (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onCreate(title, body, labels) },
                enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Submit Issue") }
            Spacer(Modifier.height(16.dp))
        }
    }
}
