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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.app.BuildConfig
import com.devpulse.app.updater.ApkInstaller
import com.devpulse.core.ui.components.ConfirmDangerDialog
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
    val rateLimit by viewModel.rateLimit.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val storageUsage by viewModel.storageUsage.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val updateInfo by viewModel.updateInfo.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showWidgetDropdown by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { TopAppBar(title = { Text("Settings & Studio") }) }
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            account?.login?.let { "@$it" } ?: "Not signed in",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Auth: ${account?.authMethod?.name ?: "None"} • Scopes: ${account?.scopes?.take(3)?.joinToString(", ").orEmpty().ifBlank { "default" }}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = onOpenAuth) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Accounts")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size)
                            ) {
                                Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }, maxLines = 1)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dynamic Material 3 Color")
                        Switch(checked = settings.dynamicColor, onCheckedChange = viewModel::setDynamicColor)
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                var gitName by remember(settings.gitUserName) { mutableStateOf(settings.gitUserName) }
                var gitEmail by remember(settings.gitUserEmail) { mutableStateOf(settings.gitUserEmail) }
                var commitTemplate by remember(settings.defaultCommitTemplate) { mutableStateOf(settings.defaultCommitTemplate) }
                var fontSizeSp by remember(settings.editorFontSizeSp) { mutableIntStateOf(settings.editorFontSizeSp) }
                var tabSize by remember(settings.editorTabSize) { mutableIntStateOf(settings.editorTabSize) }
                var autoSave by remember(settings.editorAutoSave) { mutableStateOf(settings.editorAutoSave) }

                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Developer & Editor Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = gitName, onValueChange = { gitName = it }, label = { Text("Git Author Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = gitEmail, onValueChange = { gitEmail = it }, label = { Text("Git Author Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = commitTemplate, onValueChange = { commitTemplate = it }, label = { Text("Default Commit Template") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Editor Font: ${fontSizeSp}sp")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { if (fontSizeSp > 10) fontSizeSp-- }) { Text("-") }
                            OutlinedButton(onClick = { if (fontSizeSp < 22) fontSizeSp++ }) { Text("+") }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tab Width: $tabSize spaces")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { tabSize = 2 }) { Text("2") }
                            OutlinedButton(onClick = { tabSize = 4 }) { Text("4") }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Autosave Local Drafts")
                        Switch(checked = autoSave, onCheckedChange = { autoSave = it })
                    }
                    Button(
                        onClick = { viewModel.saveDeveloperPrefs(gitName, gitEmail, commitTemplate, fontSizeSp, tabSize, autoSave) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Developer Preferences") }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Security & App Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                        Text(if (settings.hasPinLock) "App PIN: Configured" else "App PIN: Not Set")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showPinDialog = true }) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (settings.hasPinLock) "Change" else "Set PIN")
                            }
                            if (settings.hasPinLock) {
                                TextButton(onClick = { viewModel.setPin(null) }) {
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    Text("Auto-lock after backgrounding", style = MaterialTheme.typography.labelMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val options = listOf(0 to "Now", 60 to "1m", 300 to "5m", -1 to "Off")
                        options.forEachIndexed { idx, (sec, label) ->
                            SegmentedButton(
                                selected = settings.autoLockTimeoutSeconds == sec,
                                onClick = { viewModel.setAutoLockTimeout(sec) },
                                shape = SegmentedButtonDefaults.itemShape(idx, options.size)
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Notifications & Widget", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Background CI Failure Alerts")
                        Switch(checked = settings.ciAlertsEnabled, onCheckedChange = viewModel::setCiAlerts)
                    }
                    Text("CI Alert Polling Interval", style = MaterialTheme.typography.labelMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val intervals = listOf(15, 30, 60)
                        intervals.forEachIndexed { idx, mins ->
                            SegmentedButton(
                                selected = settings.pollIntervalMinutes == mins,
                                onClick = { viewModel.setPollInterval(mins) },
                                shape = SegmentedButtonDefaults.itemShape(idx, intervals.size)
                            ) {
                                Text("${mins}m", maxLines = 1)
                            }
                        }
                    }
                    Box {
                        AssistChip(
                            onClick = { showWidgetDropdown = true },
                            label = {
                                Text(
                                    settings.pinnedWidgetRepoFullName ?: "Widget Repo: Latest Any",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) }
                        )
                        DropdownMenu(expanded = showWidgetDropdown, onDismissRequest = { showWidgetDropdown = false }) {
                            DropdownMenuItem(
                                text = { Text("Latest Any Repo") },
                                onClick = {
                                    showWidgetDropdown = false
                                    viewModel.setPinnedWidgetRepo(null)
                                }
                            )
                            repos.forEach { repo ->
                                DropdownMenuItem(
                                    text = { Text(repo.fullName) },
                                    onClick = {
                                        showWidgetDropdown = false
                                        viewModel.setPinnedWidgetRepo(repo.fullName)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("In-App Downloads (${downloads.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = viewModel::refreshDownloads) { Text("Refresh") }
                    }
                    if (downloads.isEmpty()) {
                        Text("No downloaded APKs, source archives, or repo files yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        downloads.take(10).forEach { dl ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dl.fileName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${(dl.sizeBytes / 1024).coerceAtLeast(1)} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        if (dl.isApk) ApkInstaller.installApk(context, dl.localPath)
                                        else ApkInstaller.openOrShareFile(context, dl.localPath, dl.mimeType)
                                    }) {
                                        Text(if (dl.isApk) "Install" else "Open")
                                    }
                                    TextButton(onClick = { viewModel.exportDownloadToPublic(dl) }) {
                                        Text("Export")
                                    }
                                    androidx.compose.material3.IconButton(onClick = { viewModel.deleteDownload(dl) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete download", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Network & Storage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Network: ${if (isOnline) "Online" else "Offline"}", style = MaterialTheme.typography.bodySmall)
                    Text("GitHub API Rate Limit: ${rateLimit.remaining} / ${rateLimit.limit}", style = MaterialTheme.typography.bodySmall)
                    Text("Local Git Workspaces: ${storageUsage.gitWorkspacesBytes / 1024} KB", style = MaterialTheme.typography.bodySmall)
                    Text("Cache & Downloaded APKs: ${storageUsage.cacheAndApksBytes / 1024} KB", style = MaterialTheme.typography.bodySmall)
                    Text("Autosaved Drafts: ${storageUsage.draftsBytes / 1024} KB", style = MaterialTheme.typography.bodySmall)

                    OutlinedButton(onClick = viewModel::clearCache, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Offline Cache & Temp APKs")
                    }
                    OutlinedButton(
                        onClick = { showWipeConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Wipe All Credentials & Local Data")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("DevPulse App Updates & About", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Installed: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Tokens are encrypted via Android Keystore (AES-256-GCM) and never transmitted outside GitHub API.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-check on launch")
                        Switch(checked = settings.autoCheckUpdates, onCheckedChange = viewModel::setAutoCheckUpdates)
                    }
                    Button(
                        onClick = viewModel::checkForUpdate,
                        enabled = !isCheckingUpdate,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Check GitHub Releases for Update")
                    }

                    updateInfo?.let { info ->
                        if (info.isUpdateAvailable) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${info.releaseName} (${info.latestVersion})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(info.changelog.take(300), style = MaterialTheme.typography.bodySmall)
                                    when (val dl = downloadState) {
                                        is UpdateDownloadState.Downloading -> {
                                            LinearProgressIndicator(progress = { dl.progressPercent / 100f }, modifier = Modifier.fillMaxWidth())
                                            Text("Downloading ${dl.progressPercent}%", style = MaterialTheme.typography.labelSmall)
                                        }
                                        is UpdateDownloadState.ReadyToInstall -> {
                                            Button(onClick = { ApkInstaller.installApk(context, dl.localApkPath) }) {
                                                Text("Install APK Now")
                                            }
                                        }
                                        is UpdateDownloadState.Failed -> {
                                            Text(dl.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                            Button(onClick = viewModel::downloadUpdate) { Text("Retry Download") }
                                        }
                                        UpdateDownloadState.Idle -> {
                                            if (info.apkDownloadUrl != null) {
                                                Button(onClick = viewModel::downloadUpdate) {
                                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Download & Install APK")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            val url = "https://github.com/${BuildConfig.GITHUB_REPO_OWNER}/${BuildConfig.GITHUB_REPO_NAME}/releases"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        }
                    ) {
                        Text("Open GitHub Releases in Browser")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set App Lock PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 12) newPin = it },
                    label = { Text("4-12 digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setPin(newPin)
                        showPinDialog = false
                    },
                    enabled = newPin.length >= 4
                ) { Text("Save PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showWipeConfirm) {
        ConfirmDangerDialog(
            title = "Wipe All DevPulse Data?",
            message = "This permanently removes all encrypted GitHub tokens, saved accounts, local Git workspaces, drafts, and settings.",
            confirmLabel = "Wipe Everything",
            requiredTypedText = "WIPE",
            onDismiss = { showWipeConfirm = false },
            onConfirm = {
                showWipeConfirm = false
                viewModel.wipeAllData(onOpenAuth)
            }
        )
    }
}
