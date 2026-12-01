package com.devpulse.app.presentation.repos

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.devpulse.core.ui.components.EmptyStateView
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.LanguageDotChip
import com.devpulse.core.ui.components.OfflineBanner
import com.devpulse.core.ui.components.ShimmerLoadingList
import com.devpulse.core.ui.components.VisibilityChip
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.RepoFilter
import com.devpulse.domain.model.RepoSort
import com.devpulse.domain.model.RepoVisibility

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReposScreen(
    onOpenRepoDetail: (String, String) -> Unit,
    viewModel: ReposViewModel = hiltViewModel()
) {
    val reposState by viewModel.reposState.collectAsStateWithLifecycle()
    val options by viewModel.options.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(options.actionMessage) {
        options.actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Repositories") },
                actions = {
                    FilterChip(
                        selected = options.globalSearchMode,
                        onClick = { viewModel.toggleGlobalSearch(!options.globalSearchMode) },
                        label = { Text("Global") },
                        leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Rounded.Sort, contentDescription = "Sort")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            RepoSort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text("Sort by ${sort.name.lowercase().replaceFirstChar { it.uppercase() }}") },
                                    onClick = {
                                        viewModel.selectSort(sort)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.setCreateSheetVisible(true) },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New Repo") }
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
                isFromCache = (reposState as? AsyncState.Success)?.isFromCache == true
            )

            OutlinedTextField(
                value = options.searchQuery,
                onValueChange = viewModel::onSearchChange,
                placeholder = {
                    Text(
                        if (options.globalSearchMode) "Search all of GitHub & tap refresh..." else "Filter your repositories..."
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (options.searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            viewModel.onSearchChange("")
                            if (options.globalSearchMode) viewModel.refresh()
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (options.globalSearchMode && options.searchQuery.isNotBlank()) {
                Button(
                    onClick = { viewModel.refresh() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text("Search GitHub for \"${options.searchQuery}\"")
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(RepoFilter.entries) { filter ->
                    FilterChip(
                        selected = options.filter == filter,
                        onClick = { viewModel.selectFilter(filter) },
                        label = { Text(filter.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            when (val current = reposState) {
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
                    onAction = { viewModel.setCreateSheetVisible(true) }
                )
                is AsyncState.Success -> {
                    PullToRefreshBox(
                        isRefreshing = current.isRefreshing,
                        onRefresh = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(current.data, key = { it.id }) { repo ->
                                Card(
                                    onClick = { onOpenRepoDetail(repo.ownerLogin, repo.name) },
                                    modifier = Modifier.fillMaxWidth()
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
                                                text = repo.fullName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            VisibilityChip(repo.visibility)
                                        }
                                        if (!repo.description.isNullOrBlank()) {
                                            Text(
                                                text = repo.description!!,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            repo.language?.let { LanguageDotChip(it) }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text(repo.starsCount.toString(), style = MaterialTheme.typography.labelMedium)
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text(repo.forksCount.toString(), style = MaterialTheme.typography.labelMedium)
                                            }
                                            Text(
                                                repo.defaultBranch,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (options.showCreateSheet) {
        CreateRepoBottomSheet(
            isCreating = options.isCreating,
            onDismiss = { viewModel.setCreateSheetVisible(false) },
            onCreate = { name, desc, vis, initReadme, gitignore, license ->
                viewModel.createRepository(name, desc, vis, initReadme, gitignore, license) { created ->
                    onOpenRepoDetail(created.ownerLogin, created.name)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateRepoBottomSheet(
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, RepoVisibility, Boolean, String?, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf(RepoVisibility.PUBLIC) }
    var autoInit by remember { mutableStateOf(true) }
    var gitignore by remember { mutableStateOf("Android") }
    var license by remember { mutableStateOf("mit") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Create GitHub Repository", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Repository Name *") },
                placeholder = { Text("e.g. my-kotlin-app") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Visibility", style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                RepoVisibility.entries.forEachIndexed { idx, item ->
                    SegmentedButton(
                        selected = visibility == item,
                        onClick = { visibility = item },
                        shape = SegmentedButtonDefaults.itemShape(idx, RepoVisibility.entries.size)
                    ) {
                        Text(item.name.lowercase().replaceFirstChar { it.uppercase() })
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Initialize with README.md", style = MaterialTheme.typography.bodyMedium)
                    Text("Creates initial main branch commit", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = autoInit, onCheckedChange = { autoInit = it })
            }

            OutlinedTextField(
                value = gitignore,
                onValueChange = { gitignore = it },
                label = { Text(".gitignore Template (e.g. Android, Kotlin, Node, blank)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = license,
                onValueChange = { license = it },
                label = { Text("License Template (e.g. mit, apache-2.0, gpl-3.0, blank)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onCreate(
                        name,
                        description,
                        visibility,
                        autoInit,
                        gitignore.takeIf { it.isNotBlank() },
                        license.takeIf { it.isNotBlank() }
                    )
                },
                enabled = !isCreating && name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isCreating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Create Repository")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
