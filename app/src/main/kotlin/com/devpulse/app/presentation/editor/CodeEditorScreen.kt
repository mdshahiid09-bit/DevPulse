package com.devpulse.app.presentation.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devpulse.core.theme.LocalDevPulseColors
import com.devpulse.core.theme.MonospaceCodeStyle
import com.devpulse.core.ui.components.ConfirmDangerDialog
import com.devpulse.core.ui.components.ErrorStateView
import com.devpulse.core.ui.components.ShimmerLoadingList
import com.devpulse.core.ui.components.SyntaxHighlightVisualTransformation
import com.devpulse.domain.model.RepoContentItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeEditorScreen(
    onBack: () -> Unit,
    viewModel: CodeEditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val devColors = LocalDevPulseColors.current
    val isDark = isSystemInDarkTheme()
    val clipboard = LocalClipboardManager.current

    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }

    val verticalScrollState = rememberScrollState()
    var textFieldValue by remember(uiState.filePath) {
        mutableStateOf(TextFieldValue(uiState.content))
    }

    LaunchedEffect(uiState.content, uiState.filePath) {
        if (textFieldValue.text != uiState.content) {
            textFieldValue = textFieldValue.copy(text = uiState.content)
        }
    }

    LaunchedEffect(uiState.filePath, uiState.targetLine, uiState.isLoading) {
        if (!uiState.isLoading && uiState.targetLine > 1) {
            val lineHeightPx = 48
            verticalScrollState.animateScrollTo(((uiState.targetLine - 1) * lineHeightPx).coerceAtLeast(0))
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatus()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = uiState.activeTab?.fileName ?: "Code Editor",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (uiState.isLocalMode) {
                                "Local Git • ${uiState.filePath}"
                            } else {
                                "${viewModel.owner}/${viewModel.repo} (${uiState.branch})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.setExplorerVisible(true) }) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = "File Explorer")
                    }
                    IconButton(onClick = viewModel::undo, enabled = uiState.undoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = viewModel::redo, enabled = uiState.redoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = { showFindBar = !showFindBar }) {
                        Icon(Icons.Rounded.FindReplace, contentDescription = "Find & Replace")
                    }
                    if (uiState.isLocalMode) {
                        IconButton(onClick = viewModel::saveLocalFileOnly, enabled = !uiState.isReadOnly) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save File")
                        }
                    }
                    IconButton(
                        onClick = { viewModel.setCommitSheetVisible(true) },
                        enabled = !uiState.isReadOnly
                    ) {
                        Icon(
                            Icons.Rounded.CloudUpload,
                            contentDescription = "Commit",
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
            // Multi-file tab bar
            if (uiState.tabs.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(uiState.tabs) { idx, tab ->
                        val selected = idx == uiState.activeTabIndex
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectTab(idx) },
                            label = {
                                Text(
                                    text = "${if (tab.hasUnsavedChanges) "• " else ""}${tab.fileName}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = if (uiState.tabs.size > 1) {
                                {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Close tab",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { viewModel.closeTab(idx) }
                                    )
                                }
                            } else null
                        )
                    }
                }
            }

            if (showFindBar) {
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val matchCount = remember(findQuery, uiState.content) {
                            if (findQuery.isEmpty()) 0 else Regex.escape(findQuery).toRegex().findAll(uiState.content).count()
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = findQuery,
                                onValueChange = { findQuery = it },
                                label = { Text("Find ($matchCount matches)") },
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(onClick = { viewModel.replaceAll(findQuery, replaceQuery) }, enabled = matchCount > 0) {
                                Text("Replace All")
                            }
                            OutlinedButton(onClick = {
                                textFieldValue = textFieldValue.copy(selection = TextRange(0, textFieldValue.text.length))
                            }) {
                                Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Select All")
                            }
                            OutlinedButton(onClick = {
                                clipboard.setText(AnnotatedString(uiState.content))
                                viewModel.showMessage("Copied file content")
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy")
                            }
                            Spacer(Modifier.weight(1f))
                            if (!uiState.isNewFile) {
                                IconButton(onClick = { showDeleteConfirm = true }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete File", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> ShimmerLoadingList()
                uiState.errorMessage != null -> ErrorStateView(
                    message = uiState.errorMessage!!,
                    onRetry = viewModel::loadFile
                )
                uiState.isBinary -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "Binary or unsupported file type (${uiState.filePath}). Opened in read-only mode.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                else -> {
                    val lines = uiState.content.split('\n')
                    val lineCount = lines.size.coerceAtLeast(1)
                    val gutterDigits = lineCount.toString().length.coerceAtLeast(3)
                    val gutterWidth = (gutterDigits * 9 + 16).dp
                    val codeStyle = MonospaceCodeStyle.copy(
                        fontSize = uiState.editorFontSizeSp.sp,
                        lineHeight = (uiState.editorFontSizeSp + 7).sp
                    )
                    val visualTransformation = remember(uiState.filePath, isDark) {
                        SyntaxHighlightVisualTransformation(uiState.filePath, isDark)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(devColors.codeBackground)
                            .verticalScroll(verticalScrollState)
                            .padding(vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(gutterWidth)
                                .padding(horizontal = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            for (i in 1..lineCount) {
                                val isTarget = i == uiState.targetLine
                                Text(
                                    text = i.toString(),
                                    style = codeStyle,
                                    color = if (isTarget) MaterialTheme.colorScheme.primary else devColors.codeLineNumber,
                                    fontWeight = if (isTarget) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    modifier = if (isTarget) {
                                        Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                                    } else Modifier
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier
                                .width(1.dp)
                                .padding(vertical = 2.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp)
                        ) {
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = { updated ->
                                    textFieldValue = updated
                                    if (updated.text != uiState.content) {
                                        viewModel.onContentChange(updated.text)
                                    }
                                },
                                readOnly = uiState.isReadOnly,
                                textStyle = codeStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                visualTransformation = visualTransformation,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showExplorerSheet) {
        ModalBottomSheet(onDismissRequest = { viewModel.setExplorerVisible(false) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Explorer: /${uiState.explorerPath}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.explorerPath.isNotBlank()) {
                        TextButton(onClick = {
                            val parent = uiState.explorerPath.substringBeforeLast('/', "")
                            viewModel.loadExplorer(parent)
                        }) {
                            Text("Up")
                        }
                    }
                    if (uiState.isLocalMode) {
                        IconButton(onClick = { showNewFileDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = "New File")
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (uiState.isLocalMode) {
                        items(uiState.localFiles, key = { it.relativePath }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (entry.isDirectory) viewModel.loadExplorer(entry.relativePath)
                                        else viewModel.openFileTab(entry.relativePath)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else {
                        items(uiState.remoteFiles, key = { it.path }) { item ->
                            val isDir = item.type == RepoContentItem.ContentType.DIR
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isDir) viewModel.loadExplorer(item.path)
                                        else viewModel.openFileTab(item.path)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    if (isDir) Icons.Rounded.Folder else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = if (isDir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        var newName by remember { mutableStateOf("") }
        var isDir by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create in /${uiState.explorerPath}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("File or folder name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Create as folder")
                        Switch(checked = isDir, onCheckedChange = { isDir = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createLocalFileOrFolder(newName, isDir)
                        showNewFileDialog = false
                    },
                    enabled = newName.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (uiState.showCommitSheet) {
        val defaultMsg = uiState.defaultCommitTemplate.ifBlank {
            "${if (uiState.isNewFile) "Create" else "Update"} ${uiState.activeTab?.fileName ?: "files"}"
        }
        var commitMsg by remember(uiState.filePath) { mutableStateOf(defaultMsg) }
        var createBranch by remember { mutableStateOf(false) }
        var newBranch by remember { mutableStateOf("patch-${System.currentTimeMillis() / 1000}") }
        var openPr by remember { mutableStateOf(false) }

        ModalBottomSheet(onDismissRequest = { viewModel.setCommitSheetVisible(false) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (uiState.isLocalMode) "Stage & Commit Locally" else "Commit & Push to GitHub",
                    style = MaterialTheme.typography.titleLarge
                )
                OutlinedTextField(
                    value = commitMsg,
                    onValueChange = { commitMsg = it },
                    label = { Text("Commit message") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!uiState.isLocalMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Commit to a new branch")
                        Switch(checked = createBranch, onCheckedChange = { createBranch = it })
                    }
                    if (createBranch) {
                        OutlinedTextField(
                            value = newBranch,
                            onValueChange = { newBranch = it },
                            label = { Text("New branch name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Open Pull Request automatically")
                            Switch(checked = openPr, onCheckedChange = { openPr = it })
                        }
                    }
                }
                Button(
                    onClick = { viewModel.commitAndPush(commitMsg, createBranch, newBranch, openPr) },
                    enabled = commitMsg.isNotBlank() && !uiState.isCommitting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (uiState.isCommitting) "Committing..." else if (uiState.isLocalMode) "Commit Locally" else "Commit & Push")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDangerDialog(
            title = "Delete ${uiState.filePath}?",
            message = if (uiState.isLocalMode) {
                "This will delete ${uiState.filePath} from your local Git workspace."
            } else {
                "This will commit a deletion of ${uiState.filePath} to branch ${uiState.branch}."
            },
            confirmLabel = "Delete File",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteCurrentFile("Delete ${uiState.filePath}", onBack)
            }
        )
    }
}
