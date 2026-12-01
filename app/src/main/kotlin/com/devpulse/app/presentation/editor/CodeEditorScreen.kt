package com.devpulse.app.presentation.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.core.theme.LocalDevPulseColors
import com.devpulse.core.theme.MonospaceCodeStyle
import com.devpulse.core.ui.components.ConfirmDangerDialog
import com.devpulse.core.ui.components.EmptyStateView
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.ShimmerLoadingList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeEditorScreen(
    onBack: () -> Unit,
    viewModel: CodeEditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val devColors = LocalDevPulseColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            uiState.filePath.substringAfterLast("/"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${viewModel.owner}/${viewModel.repo} @ ${uiState.branch}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::undo, enabled = uiState.undoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = viewModel::redo, enabled = uiState.redoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = { showFindReplace = !showFindReplace }) {
                        Icon(Icons.Rounded.FindReplace, contentDescription = "Find and Replace")
                    }
                    if (!uiState.isNewFile) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete File")
                        }
                    }
                    IconButton(
                        onClick = { viewModel.setCommitSheetVisible(true) },
                        enabled = uiState.hasUnsavedChanges && !uiState.isBinary
                    ) {
                        Icon(
                            Icons.Rounded.CloudUpload,
                            contentDescription = "Commit & Push",
                            tint = if (uiState.hasUnsavedChanges) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
            if (uiState.targetLine > 1) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Opened from CI Build Error • Check line ${uiState.targetLine}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showFindReplace) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = findQuery,
                            onValueChange = { findQuery = it },
                            label = { Text("Find") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = replaceQuery,
                            onValueChange = { replaceQuery = it },
                            label = { Text("Replace") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = { viewModel.replaceAll(findQuery, replaceQuery) },
                        enabled = findQuery.isNotEmpty(),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Replace All")
                    }
                }
            }

            when {
                uiState.isLoading -> ShimmerLoadingList(itemCount = 4)
                uiState.errorMessage != null -> ErrorStateView(
                    message = uiState.errorMessage!!,
                    onRetry = viewModel::loadFile
                )
                uiState.isBinary -> EmptyStateView(
                    title = "Binary File",
                    message = "${uiState.filePath} cannot be edited as plain text."
                )
                else -> {
                    val lineCount = maxOf(1, uiState.content.count { it == '\n' } + 1)
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(devColors.codeBackground)
                            .verticalScroll(vScroll)
                            .padding(vertical = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(46.dp)
                                .padding(horizontal = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            for (lineNum in 1..lineCount) {
                                Text(
                                    text = lineNum.toString(),
                                    style = MonospaceCodeStyle,
                                    color = if (lineNum == uiState.targetLine) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        devColors.codeLineNumber
                                    },
                                    fontWeight = if (lineNum == uiState.targetLine) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }

                        BasicTextField(
                            value = uiState.content,
                            onValueChange = viewModel::onContentChange,
                            textStyle = MonospaceCodeStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(hScroll)
                                .padding(end = 16.dp)
                        )
                    }
                }
            }
        }
    }

    if (uiState.showCommitSheet) {
        CommitAndPushSheet(
            filePath = uiState.filePath,
            currentBranch = uiState.branch,
            isCommitting = uiState.isCommitting,
            onDismiss = { viewModel.setCommitSheetVisible(false) },
            onCommit = { msg, desc, newBranch, createPr ->
                viewModel.commitAndPush(msg, desc, newBranch, createPr)
            }
        )
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "Delete ${uiState.filePath}?",
            message = "This will commit a file deletion directly to ${uiState.branch}.",
            confirmLabel = "Delete & Push",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteFile("Delete ${uiState.filePath}", onBack)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommitAndPushSheet(
    filePath: String,
    currentBranch: String,
    isCommitting: Boolean,
    onDismiss: () -> Unit,
    onCommit: (String, String, String?, Boolean) -> Unit
) {
    var message by remember { mutableStateOf("Update ${filePath.substringAfterLast("/")}") }
    var description by remember { mutableStateOf("") }
    var createNewBranch by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("devpulse/edit-${System.currentTimeMillis() % 10000}") }
    var openPr by remember { mutableStateOf(true) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Commit & Push Changes", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Commit message *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Extended description (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = !createNewBranch, onClick = { createNewBranch = false })
                Text("Commit directly to $currentBranch")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = createNewBranch, onClick = { createNewBranch = true })
                Text("Create a new branch & start a Pull Request")
            }

            if (createNewBranch) {
                OutlinedTextField(
                    value = newBranchName,
                    onValueChange = { newBranchName = it },
                    label = { Text("New branch name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Automatically open Pull Request")
                    Switch(checked = openPr, onCheckedChange = { openPr = it })
                }
            }

            Button(
                onClick = {
                    onCommit(
                        message,
                        description,
                        if (createNewBranch) newBranchName else null,
                        createNewBranch && openPr
                    )
                },
                enabled = !isCommitting && message.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isCommitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Commit & Push")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
