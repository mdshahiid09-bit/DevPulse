package com.devpulse.app.presentation.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.app.BuildConfig
import com.devpulse.app.updater.ApkInstaller
import com.devpulse.domain.model.ThemeMode
import com.devpulse.domain.model.UpdateDownloadState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenAuth: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val account by viewModel.activeAccount.collectAsStateWithLifecycle()
    val repos by viewModel.cachedRepos.collectAsStateWithLifecycle()
    val updateInfo by viewModel.updateInfo.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showWidgetDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { TopAppBar(title = { Text("Settings & App Updates") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(account?.login?.let { "@$it" } ?: "Not signed in", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Auth method: ${account?.authMethod?.name ?: "None"}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = onOpenAuth) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Accounts")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("In-App Updater", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Installed version: v${BuildConfig.VERSION_NAME} • Repo: ${BuildConfig.GITHUB_REPO_OWNER}/${BuildConfig.GITHUB_REPO_NAME}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-check updates on launch")
                        Switch(checked = settings.autoCheckUpdates, onCheckedChange = viewModel::setAutoCheckUpdates)
                    }

                    Button(
                        onClick = viewModel::checkForUpdate,
                        enabled = !isCheckingUpdate,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Check for Updates")
                    }

                    updateInfo?.let { info ->
                        Text("Latest release: ${info.latestVersion}", style = MaterialTheme.typography.titleSmall)
                        if (info.changelog.isNotBlank()) {
                            Text(info.changelog, style = MaterialTheme.typography.bodySmall)
                        }
                        if (info.isUpdateAvailable) {
                            when (val dl = downloadState) {
                                is UpdateDownloadState.Downloading -> {
                                    LinearProgressIndicator(
                                        progress = { dl.progressPercent / 100f },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Downloading ${dl.progressPercent}%", style = MaterialTheme.typography.labelSmall)
                                }
                                is UpdateDownloadState.ReadyToInstall -> {
                                    Button(
                                        onClick = { ApkInstaller.installApk(context, dl.localApkPath) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Install ${info.latestVersion}")
                                    }
                                }
                                is UpdateDownloadState.Failed -> {
                                    Text(dl.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                    Button(onClick = viewModel::downloadUpdate, modifier = Modifier.fillMaxWidth()) {
                                        Text("Retry APK Download")
                                    }
                                }
                                UpdateDownloadState.Idle -> {
                                    if (info.apkDownloadUrl != null) {
                                        Button(onClick = viewModel::downloadUpdate, modifier = Modifier.fillMaxWidth()) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Download & Install APK")
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.htmlUrl))) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Open Release on GitHub")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance (Material 3)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size)
                            ) {
                                Text(mode.name.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Material You Dynamic Color")
                        Switch(checked = settings.dynamicColor, onCheckedChange = viewModel::setDynamicColor)
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Security, CI Alerts & Widget", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Biometric App Lock")
                        Switch(checked = settings.biometricLockEnabled, onCheckedChange = viewModel::setBiometricLock)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Background CI Failure Alerts")
                        Switch(checked = settings.ciAlertsEnabled, onCheckedChange = viewModel::setCiAlerts)
                    }

                    Text("Home Screen Glance Widget Repo", style = MaterialTheme.typography.labelLarge)
                    Box {
                        AssistChip(
                            onClick = { showWidgetDropdown = true },
                            label = { Text(settings.pinnedWidgetRepoFullName ?: "Latest across all repos") },
                            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) }
                        )
                        DropdownMenu(expanded = showWidgetDropdown, onDismissRequest = { showWidgetDropdown = false }) {
                            DropdownMenuItem(
                                text = { Text("Latest across all repos") },
                                onClick = {
                                    showWidgetDropdown = false
                                    viewModel.setPinnedWidgetRepo(null)
                                }
                            )
                            repos.forEach { r ->
                                DropdownMenuItem(
                                    text = { Text(r.fullName) },
                                    onClick = {
                                        showWidgetDropdown = false
                                        viewModel.setPinnedWidgetRepo(r.fullName)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(onClick = viewModel::clearCache, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Clear Offline Room Cache")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
