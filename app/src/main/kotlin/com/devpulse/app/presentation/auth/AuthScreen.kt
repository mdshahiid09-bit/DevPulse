package com.devpulse.app.presentation.auth

import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    canNavigateBack: Boolean,
    pendingOAuthCode: String?,
    onClearPendingCode: () -> Unit,
    onAuthenticated: () -> Unit,
    onBack: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showToken by remember { mutableStateOf(false) }
    var accountPendingDelete by remember { mutableStateOf<com.devpulse.domain.model.GitHubAccount?>(null) }

    LaunchedEffect(pendingOAuthCode) {
        if (!pendingOAuthCode.isNullOrBlank()) {
            viewModel.handleOAuthRedirectCode(pendingOAuthCode, onAuthenticated)
            onClearPendingCode()
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("GitHub Authentication") },
                navigationIcon = {
                    if (canNavigateBack) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Connect to GitHub", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Manage repositories, edit & push code, trigger Actions workflows, inspect build error logs, and publish releases.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            PrimaryTabRow(selectedTabIndex = uiState.selectedTab) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("Access Token") },
                    icon = { Icon(Icons.Rounded.Key, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("Device Login") },
                    icon = { Icon(Icons.Rounded.Devices, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 2,
                    onClick = { viewModel.selectTab(2) },
                    text = { Text("Browser OAuth") },
                    icon = { Icon(Icons.Rounded.Language, contentDescription = null) }
                )
            }

            when (uiState.selectedTab) {
                0 -> {
                    OutlinedTextField(
                        value = uiState.patToken,
                        onValueChange = viewModel::onPatChange,
                        label = { Text("GitHub Personal Access Token (ghp_ / github_pat_)") },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row {
                                IconButton(onClick = {
                                    clipboard.getText()?.text?.let { viewModel.onPatChange(it) }
                                }) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste token")
                                }
                                IconButton(onClick = { showToken = !showToken }) {
                                    Icon(
                                        if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle visibility"
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.hostUrl,
                        onValueChange = viewModel::onHostUrlChange,
                        label = { Text("API Host URL (default: https://api.github.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            val url = "https://github.com/settings/tokens/new?scopes=repo,workflow,delete_repo,read:org,notifications,gist&description=DevPulse+Android"
                            runCatching {
                                CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
                            }.onFailure {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate Token on GitHub")
                        }

                        Button(
                            onClick = { viewModel.loginWithPat(onAuthenticated) },
                            enabled = !uiState.isLoading
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Verify & Sign In")
                        }
                    }
                }

                1 -> {
                    OutlinedTextField(
                        value = uiState.oauthClientId,
                        onValueChange = viewModel::onClientIdChange,
                        label = { Text("GitHub OAuth App Client ID") },
                        supportingText = { Text("Enable 'Device Authorization Flow' in your GitHub OAuth App settings") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val challenge = uiState.deviceChallenge
                    if (challenge != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("One-Time Verification Code", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = challenge.userCode,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        clipboard.setText(AnnotatedString(challenge.userCode))
                                        scope.launch { snackbarHostState.showSnackbar("Code copied!") }
                                    }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copy Code")
                                    }
                                    Button(onClick = {
                                        clipboard.setText(AnnotatedString(challenge.userCode))
                                        runCatching {
                                            CustomTabsIntent.Builder().build()
                                                .launchUrl(context, Uri.parse(challenge.verificationUri))
                                        }.onFailure {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(challenge.verificationUri)))
                                        }
                                    }) {
                                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Browser")
                                    }
                                }
                                if (uiState.isPollingDeviceFlow) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("Waiting for browser authorization...", style = MaterialTheme.typography.bodySmall)
                                        TextButton(onClick = viewModel::cancelDeviceFlow) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.startDeviceFlow(onAuthenticated) },
                        enabled = !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (challenge == null) "Start Direct Browser Device Login" else "Generate New Code")
                    }
                }

                2 -> {
                    OutlinedTextField(
                        value = uiState.oauthClientId,
                        onValueChange = viewModel::onClientIdChange,
                        label = { Text("GitHub OAuth / GitHub App Client ID") },
                        supportingText = { Text("Uses PKCE (S256) — no client secret stored in APK. Callback: devpulse://oauth-callback") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (uiState.oauthClientId.isBlank()) {
                                scope.launch { snackbarHostState.showSnackbar("Enter OAuth Client ID first") }
                                return@Button
                            }
                            val pkce = viewModel.preparePkceBrowserAuth()
                            val authUrl = Uri.parse("https://github.com/login/oauth/authorize")
                                .buildUpon()
                                .appendQueryParameter("client_id", uiState.oauthClientId.trim())
                                .appendQueryParameter("redirect_uri", "devpulse://oauth-callback")
                                .appendQueryParameter("scope", "repo workflow delete_repo read:org notifications gist")
                                .appendQueryParameter("state", pkce.state)
                                .appendQueryParameter("code_challenge", pkce.codeChallenge)
                                .appendQueryParameter("code_challenge_method", "S256")
                                .build()
                            runCatching {
                                CustomTabsIntent.Builder().build().launchUrl(context, authUrl)
                            }.onFailure {
                                context.startActivity(Intent(Intent.ACTION_VIEW, authUrl))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Authorize in Browser (PKCE)")
                    }
                }
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (accounts.isNotEmpty()) {
                Text("Saved Accounts", style = MaterialTheme.typography.titleMedium)
                accounts.forEach { acc ->
                    Card(
                        onClick = { viewModel.switchAccount(acc.id, onAuthenticated) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = acc.avatarUrl,
                                    contentDescription = acc.login,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                )
                                Column {
                                    Text("@${acc.login}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${acc.authMethod.name} • ${acc.scopes.take(3).joinToString(", ").ifBlank { "token" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (acc.isActive) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Active",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { accountPendingDelete = acc }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove account")
                                }
                            }
                        }
                    }
                }
            }
        }

        accountPendingDelete?.let { acc ->
            AlertDialog(
                onDismissRequest = { accountPendingDelete = null },
                title = { Text("Disconnect @${acc.login}?") },
                text = { Text("This will remove the saved encrypted token for @${acc.login} from this device.") },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.removeAccount(acc.id)
                        accountPendingDelete = null
                    }) {
                        Text("Disconnect", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { accountPendingDelete = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
