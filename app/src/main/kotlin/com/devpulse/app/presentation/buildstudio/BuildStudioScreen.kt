package com.devpulse.app.presentation.buildstudio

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.app.updater.ApkInstaller
import com.devpulse.core.ui.components.WorkflowStatusBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildStudioScreen(
    onOpenMenu: (() -> Unit)? = null,
    onOpenRunDetail: (String, String, Long) -> Unit,
    viewModel: BuildStudioViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showRepoMenu by remember { mutableStateOf(false) }
    var showBranchMenu by remember { mutableStateOf(false) }
    var showSigningSheet by remember { mutableStateOf(false) }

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
                title = { Text("Android Build Studio") },
                navigationIcon = {
                    if (onOpenMenu != null) {
                        IconButton(onClick = onOpenMenu) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSigningSheet = true }) {
                        Icon(Icons.Rounded.Key, contentDescription = "Release Signing Secrets")
                    }
                    IconButton(onClick = viewModel::refreshBuilds) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        AssistChip(
                            onClick = { showRepoMenu = true },
                            label = {
                                Text(
                                    uiState.selectedRepo?.fullName ?: "Select Repo",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) }
                        )
                        DropdownMenu(expanded = showRepoMenu, onDismissRequest = { showRepoMenu = false }) {
                            uiState.repos.forEach { r ->
                                DropdownMenuItem(
                                    text = { Text(r.fullName) },
                                    onClick = {
                                        showRepoMenu = false
                                        viewModel.selectRepo(r)
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        AssistChip(
                            onClick = { showBranchMenu = true },
                            label = { Text(uiState.selectedBranch, maxLines = 1) },
                            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) }
                        )
                        DropdownMenu(expanded = showBranchMenu, onDismissRequest = { showBranchMenu = false }) {
                            uiState.branches.forEach { b ->
                                DropdownMenuItem(
                                    text = { Text(b.name) },
                                    onClick = {
                                        showBranchMenu = false
                                        viewModel.selectBranch(b.name)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isDetecting || uiState.isBusy) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            uiState.detection?.let { det ->
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (det.hasAppModule) Icons.Rounded.Android else Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (det.hasAppModule) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                                Text("Project Inspection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text("Gradle Wrapper: ${if (det.hasGradleWrapper) "Detected" else "Missing"}")
                            Text("App Module: ${if (det.hasAppModule) "Detected" else "Not found"}")
                            det.applicationId?.let { Text("Application ID: $it", style = MaterialTheme.typography.bodySmall) }
                            det.versionName?.let { Text("Version: $it", style = MaterialTheme.typography.bodySmall) }
                            Text(
                                "Build Workflow: ${det.existingWorkflowPath ?: "Not configured (can generate safely)"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Cloud Build Configuration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            BuildTargetType.entries.forEachIndexed { idx, target ->
                                SegmentedButton(
                                    selected = uiState.selectedTarget == target,
                                    onClick = { viewModel.selectTarget(target) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, BuildTargetType.entries.size)
                                ) {
                                    Text(
                                        when (target) {
                                            BuildTargetType.DEBUG_APK -> "Debug"
                                            BuildTargetType.RELEASE_APK -> "Rel APK"
                                            BuildTargetType.RELEASE_AAB -> "Rel AAB"
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (uiState.selectedTarget.isSignedRelease) {
                            val hasKeys = setOf("KEYSTORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD").all { it in uiState.configuredSecrets }
                            Text(
                                text = if (hasKeys) "Signed Release: Signing secrets configured in GitHub Actions." else "Signed Release requires KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD secrets (tap Key icon above).",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasKeys) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text("Unsigned Debug Build", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedTextField(
                            value = uiState.customGradleTask,
                            onValueChange = viewModel::onCustomTaskChange,
                            label = { Text("Custom Gradle Task (default: ${uiState.selectedTarget.gradleTask})") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = viewModel::triggerExistingBuild,
                                enabled = !uiState.isBusy && uiState.selectedRepo != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start Cloud Build", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = viewModel::installBuildWorkflowAndTrigger,
                                enabled = !uiState.isBusy && uiState.selectedRepo != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Generate Workflow", maxLines = 1)
                            }
                        }
                    }
                }
            }

            uiState.downloadedApk?.let { apk ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                                Text("APK Ready: ${apk.fileName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                "Package: ${apk.packageId ?: "unknown"} • Version: ${apk.versionName ?: "?"} • ${apk.sizeBytes / 1024} KB",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(onClick = { ApkInstaller.installApk(context, apk.localPath) }) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Install APK")
                            }
                        }
                    }
                }
            }

            item {
                Text("Build History (${uiState.runs.size})", style = MaterialTheme.typography.titleMedium)
            }

            items(uiState.runs, key = { it.id }) { run ->
                val parts = run.repoFullName.split("/")
                val artifacts = uiState.artifactsForRun[run.id]
                Card(
                    onClick = { if (parts.size == 2) onOpenRunDetail(parts[0], parts[1], run.id) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${run.name} #${run.runNumber}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${run.branch ?: "main"} • ${run.commitSha.take(7)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            WorkflowStatusBadge(run.status, run.conclusion)
                        }
                        if (run.conclusion == "success") {
                            if (artifacts == null) {
                                TextButton(onClick = { viewModel.loadArtifactsForRun(run.id) }) {
                                    Text("Check APK Artifacts")
                                }
                            } else if (artifacts.isEmpty()) {
                                Text("No artifacts attached to this run.", style = MaterialTheme.typography.labelSmall)
                            } else {
                                artifacts.forEach { art ->
                                    OutlinedButton(
                                        onClick = { viewModel.downloadAndInspectArtifact(art) },
                                        enabled = !uiState.isBusy
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Download ${art.name} (${art.sizeInBytes / 1024} KB)")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSigningSheet) {
        var secretName by remember { mutableStateOf("KEYSTORE_PASSWORD") }
        var secretValue by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showSigningSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Release Signing Secrets", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Secrets are encrypted on-device with the repository's LibSodium public key and stored in GitHub Actions Secrets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(value = secretName, onValueChange = { secretName = it.uppercase() }, label = { Text("Secret Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = secretValue,
                    onValueChange = { secretValue = it },
                    label = { Text("Secret Value") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        viewModel.saveSigningSecret(secretName, secretValue)
                        secretValue = ""
                    },
                    enabled = secretName.isNotBlank() && secretValue.isNotBlank() && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Encrypt & Save Secret") }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
