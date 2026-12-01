package com.devpulse.app.presentation.repos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.core.ui.components.ConfirmDangerDialog
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.ShimmerLoadingList
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.RepoVisibility

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoSettingsScreen(
    onBack: () -> Unit,
    onRepoDeleted: () -> Unit,
    viewModel: RepoDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingVisibility by remember { mutableStateOf<RepoVisibility?>(null) }
    var pendingDeleteSecret by remember { mutableStateOf<String?>(null) }
    var pendingRemoveCollab by remember { mutableStateOf<String?>(null) }
    var newSecretName by remember { mutableStateOf("") }
    var newSecretValue by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.loadAdminData()
    }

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
                title = { Text("Repository Admin & Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        when (val repoState = uiState.repoState) {
            is AsyncState.Loading -> ShimmerLoadingList(modifier = Modifier.padding(padding))
            is AsyncState.Error -> ErrorStateView(
                message = repoState.message,
                onRetry = viewModel::loadAll,
                modifier = Modifier.padding(padding)
            )
            is AsyncState.Empty -> Unit
            is AsyncState.Success -> {
                val repo = repoState.data
                var name by remember(repo.name) { mutableStateOf(repo.name) }
                var description by remember(repo.description) { mutableStateOf(repo.description ?: "") }
                var topics by remember(repo.topics) { mutableStateOf(repo.topics.joinToString(", ")) }
                var defaultBranch by remember(repo.defaultBranch) { mutableStateOf(repo.defaultBranch) }
                var archived by remember(repo.isArchived) { mutableStateOf(repo.isArchived) }
                var newCollaborator by remember { mutableStateOf("") }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Visibility Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Switch repository between Public and Private anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                RepoVisibility.entries.forEachIndexed { idx, vis ->
                                    SegmentedButton(
                                        selected = repo.visibility == vis,
                                        onClick = {
                                            if (repo.visibility != vis) pendingVisibility = vis
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(idx, RepoVisibility.entries.size)
                                    ) {
                                        Text(vis.name.lowercase().replaceFirstChar { it.uppercase() })
                                    }
                                }
                            }
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("General Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Repository Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = topics, onValueChange = { topics = it }, label = { Text("Topics (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = defaultBranch, onValueChange = { defaultBranch = it }, label = { Text("Default Branch") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Archive Repository (Read-only)")
                                Switch(checked = archived, onCheckedChange = { archived = it })
                            }

                            Button(
                                onClick = { viewModel.updateMetadata(name, description, topics, defaultBranch, archived) },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Repository Settings")
                            }
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Collaborators (${uiState.collaborators.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newCollaborator,
                                    onValueChange = { newCollaborator = it },
                                    label = { Text("GitHub username") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        viewModel.addCollaborator(newCollaborator, "push")
                                        newCollaborator = ""
                                    },
                                    enabled = newCollaborator.isNotBlank()
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = "Invite")
                                }
                            }
                            uiState.collaborators.forEach { collab ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("@${collab.login} (${collab.permission})", style = MaterialTheme.typography.bodySmall)
                                    IconButton(onClick = { pendingRemoveCollab = collab.login }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove collaborator")
                                    }
                                }
                            }
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Actions Secrets (${uiState.secrets.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Secrets are encrypted on-device with the repository's public key before upload and can never be read back.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = newSecretName,
                                onValueChange = { newSecretName = it.uppercase() },
                                label = { Text("Secret Name (e.g. KEYSTORE_PASSWORD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newSecretValue,
                                onValueChange = { newSecretValue = it },
                                label = { Text("Secret Value") },
                                singleLine = true,
                                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    viewModel.putSecret(newSecretName, newSecretValue)
                                    newSecretName = ""
                                    newSecretValue = ""
                                },
                                enabled = newSecretName.isNotBlank() && newSecretValue.isNotBlank() && !uiState.isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Encrypt & Save Secret")
                            }
                            if (uiState.secrets.isEmpty()) {
                                Text("No repository secrets configured.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                uiState.secrets.forEach { secret ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(secret.name, style = MaterialTheme.typography.bodyMedium)
                                        IconButton(onClick = { pendingDeleteSecret = secret.name }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Secret")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Security & Pages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val pages = uiState.pagesInfo
                            Text(
                                text = if (pages?.url != null) "GitHub Pages: ${pages.url} (${pages.status ?: "active"})" else "GitHub Pages: Not configured",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (uiState.dependabotNotice != null) {
                                Text(
                                    text = uiState.dependabotNotice!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Dependabot Alerts: ${uiState.dependabotAlerts.size} open/recent",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                uiState.dependabotAlerts.take(3).forEach { alert ->
                                    Text(
                                        text = "#${alert.number} [${alert.severity}] ${alert.packageName}: ${alert.summary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Danger Zone", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            Text("Deleting ${repo.fullName} permanently removes code, issues, workflows, and releases.", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Delete Repository")
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                pendingDeleteSecret?.let { sec ->
                    ConfirmDangerDialog(
                        title = "Delete Secret $sec?",
                        message = "Workflows referencing secrets.$sec will fail until recreated.",
                        confirmLabel = "Delete Secret",
                        onDismiss = { pendingDeleteSecret = null },
                        onConfirm = {
                            viewModel.deleteSecret(sec)
                            pendingDeleteSecret = null
                        }
                    )
                }

                pendingRemoveCollab?.let { login ->
                    ConfirmDangerDialog(
                        title = "Remove @$login?",
                        message = "Revoke collaborator access for @$login on ${repo.fullName}?",
                        confirmLabel = "Remove",
                        onDismiss = { pendingRemoveCollab = null },
                        onConfirm = {
                            viewModel.removeCollaborator(login)
                            pendingRemoveCollab = null
                        }
                    )
                }

                pendingVisibility?.let { targetVis ->
                    ConfirmDangerDialog(
                        title = "Change Visibility to ${targetVis.name}?",
                        message = "Are you sure you want to make ${repo.fullName} ${targetVis.name.lowercase()}?",
                        confirmLabel = "Change Visibility",
                        onDismiss = { pendingVisibility = null },
                        onConfirm = {
                            viewModel.updateVisibility(targetVis)
                            pendingVisibility = null
                        }
                    )
                }

                if (showDeleteConfirm) {
                    ConfirmDangerDialog(
                        title = "Delete ${repo.fullName}?",
                        message = "This action cannot be undone.",
                        confirmLabel = "Delete Forever",
                        requiredTypedText = repo.name,
                        onDismiss = { showDeleteConfirm = false },
                        onConfirm = {
                            showDeleteConfirm = false
                            viewModel.deleteRepository(onRepoDeleted)
                        }
                    )
                }
            }
        }
    }
}
