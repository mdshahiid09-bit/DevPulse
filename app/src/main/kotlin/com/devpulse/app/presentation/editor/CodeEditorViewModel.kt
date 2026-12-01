package com.devpulse.app.presentation.editor

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.core.ui.components.CodeLanguage
import com.devpulse.domain.model.CommitPushRequest
import com.devpulse.domain.model.FileEditChange
import com.devpulse.domain.model.LocalFileEntry
import com.devpulse.domain.model.RepoContentItem
import com.devpulse.domain.repository.LocalGitRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder
import javax.inject.Inject

data class EditorTab(
    val path: String,
    val content: String = "",
    val originalContent: String = "",
    val isBinary: Boolean = false,
    val isNewFile: Boolean = false,
    val isReadOnly: Boolean = false,
    val targetLine: Int = 1,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
) {
    val fileName: String get() = path.substringAfterLast('/')
    val hasUnsavedChanges: Boolean get() = content != originalContent || isNewFile
}

data class CodeEditorUiState(
    val tabs: List<EditorTab> = emptyList(),
    val activeTabIndex: Int = 0,
    val branch: String = "main",
    val isLocalMode: Boolean = false,
    val workspacePath: String? = null,
    val isLoading: Boolean = true,
    val isCommitting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val showCommitSheet: Boolean = false,
    val showExplorerSheet: Boolean = false,
    val explorerPath: String = "",
    val remoteFiles: List<RepoContentItem> = emptyList(),
    val localFiles: List<LocalFileEntry> = emptyList(),
    val editorFontSizeSp: Int = 13,
    val editorTabSize: Int = 4,
    val autoSaveDrafts: Boolean = true,
    val defaultCommitTemplate: String = ""
) {
    val activeTab: EditorTab? get() = tabs.getOrNull(activeTabIndex)
    val filePath: String get() = activeTab?.path ?: ""
    val content: String get() = activeTab?.content ?: ""
    val originalContent: String get() = activeTab?.originalContent ?: ""
    val targetLine: Int get() = activeTab?.targetLine ?: 1
    val isBinary: Boolean get() = activeTab?.isBinary ?: false
    val isNewFile: Boolean get() = activeTab?.isNewFile ?: false
    val isReadOnly: Boolean get() = activeTab?.isReadOnly ?: false
    val hasUnsavedChanges: Boolean get() = tabs.any { it.hasUnsavedChanges }
    val undoStack: List<String> get() = activeTab?.undoStack ?: emptyList()
    val redoStack: List<String> get() = activeTab?.redoStack ?: emptyList()
}

@HiltViewModel
class CodeEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val context: Context,
    private val repoRepository: RepoRepository,
    private val localGitRepository: LocalGitRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val owner: String = checkNotNull(savedStateHandle["owner"])
    val repo: String = checkNotNull(savedStateHandle["repo"])
    private val rawBranch: String = URLDecoder.decode(checkNotNull(savedStateHandle["branch"]), "UTF-8")
    private val encodedPath: String = checkNotNull(savedStateHandle["path"])
    private val startLine: Int = savedStateHandle["line"] ?: 1
    private val decodedPath: String = URLDecoder.decode(encodedPath, "UTF-8")

    private val isLocalMode: Boolean = owner == "__local__"
    private val localWorkspacePath: String? = if (isLocalMode) {
        File(context.filesDir, "git_workspaces/$repo").absolutePath
    } else null

    private val _uiState = MutableStateFlow(
        CodeEditorUiState(
            branch = rawBranch,
            isLocalMode = isLocalMode,
            workspacePath = localWorkspacePath
        )
    )
    val uiState: StateFlow<CodeEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = settingsRepository.observeSettings().first()
            _uiState.update {
                it.copy(
                    editorFontSizeSp = settings.editorFontSizeSp,
                    editorTabSize = settings.editorTabSize,
                    autoSaveDrafts = settings.editorAutoSave,
                    defaultCommitTemplate = settings.defaultCommitTemplate
                )
            }
        }
        openFileTab(decodedPath, startLine)
        loadExplorer("")
    }

    fun loadFile() {
        val currentPath = _uiState.value.activeTab?.path ?: decodedPath
        openFileTab(currentPath, startLine, forceReload = true)
    }

    fun openFileTab(path: String, line: Int = 1, forceReload: Boolean = false) {
        val existingIdx = _uiState.value.tabs.indexOfFirst { it.path == path }
        if (existingIdx >= 0 && !forceReload) {
            _uiState.update { state ->
                val updatedTabs = state.tabs.toMutableList()
                updatedTabs[existingIdx] = updatedTabs[existingIdx].copy(targetLine = line)
                state.copy(tabs = updatedTabs, activeTabIndex = existingIdx, showExplorerSheet = false)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, showExplorerSheet = false) }
            val readOnlyType = CodeLanguage.isBinaryOrUnsupported(path)

            if (isLocalMode && localWorkspacePath != null) {
                if (readOnlyType) {
                    upsertTab(EditorTab(path = path, isBinary = true, isReadOnly = true, targetLine = line))
                    return@launch
                }
                localGitRepository.readFile(localWorkspacePath, path)
                    .onSuccess { text ->
                        val draft = loadDraftIfNewer(path)
                        upsertTab(
                            EditorTab(
                                path = path,
                                content = draft ?: text,
                                originalContent = text,
                                targetLine = line
                            )
                        )
                    }
                    .onFailure {
                        upsertTab(EditorTab(path = path, isNewFile = true, targetLine = line))
                    }
            } else {
                val resolvedBranch = if (rawBranch == "HEAD") {
                    repoRepository.getRepository(owner, repo).getOrNull()?.defaultBranch ?: "main"
                } else {
                    rawBranch
                }
                _uiState.update { it.copy(branch = resolvedBranch) }
                if (readOnlyType) {
                    upsertTab(EditorTab(path = path, isBinary = true, isReadOnly = true, targetLine = line))
                    return@launch
                }
                repoRepository.getFileContent(owner, repo, path, resolvedBranch)
                    .onSuccess { res ->
                        val draft = loadDraftIfNewer(path)
                        upsertTab(
                            EditorTab(
                                path = path,
                                content = draft ?: res.content,
                                originalContent = res.content,
                                isBinary = res.isBinary,
                                isReadOnly = res.isBinary,
                                targetLine = line
                            )
                        )
                    }
                    .onFailure { err ->
                        val isNotFound = err.message?.contains("404") == true
                        if (isNotFound) {
                            upsertTab(EditorTab(path = path, isNewFile = true, targetLine = line))
                        } else {
                            _uiState.update {
                                it.copy(isLoading = false, errorMessage = err.message ?: "Failed to load file")
                            }
                        }
                    }
            }
        }
    }

    private fun upsertTab(tab: EditorTab) {
        _uiState.update { state ->
            val list = state.tabs.toMutableList()
            val idx = list.indexOfFirst { it.path == tab.path }
            val targetIdx = if (idx >= 0) {
                list[idx] = tab
                idx
            } else {
                list.add(tab)
                list.lastIndex
            }
            state.copy(tabs = list, activeTabIndex = targetIdx, isLoading = false)
        }
    }

    fun selectTab(index: Int) {
        if (index in _uiState.value.tabs.indices) {
            _uiState.update { it.copy(activeTabIndex = index) }
        }
    }

    fun closeTab(index: Int) {
        _uiState.update { state ->
            if (index !in state.tabs.indices || state.tabs.size <= 1) return@update state
            val list = state.tabs.toMutableList()
            list.removeAt(index)
            val nextIdx = index.coerceAtMost(list.lastIndex)
            state.copy(tabs = list, activeTabIndex = nextIdx)
        }
    }

    fun onContentChange(newText: String) {
        val state = _uiState.value
        val active = state.activeTab ?: return
        if (active.isReadOnly || newText == active.content) return

        // Auto-indent when user presses Enter
        val finalContent = if (newText.length == active.content.length + 1) {
            applyAutoIndentIfNewline(active.content, newText)
        } else {
            newText
        }

        _uiState.update { s ->
            val list = s.tabs.toMutableList()
            val idx = s.activeTabIndex
            if (idx in list.indices) {
                list[idx] = list[idx].copy(
                    content = finalContent,
                    undoStack = (list[idx].undoStack + active.content).takeLast(50),
                    redoStack = emptyList()
                )
            }
            s.copy(tabs = list)
        }

        if (state.autoSaveDrafts) {
            saveDraftAsync(active.path, finalContent)
        }
    }

    private fun applyAutoIndentIfNewline(oldText: String, newText: String): String {
        // Find where the single character was inserted
        var diffIdx = 0
        while (diffIdx < oldText.length && oldText[diffIdx] == newText[diffIdx]) {
            diffIdx++
        }
        if (diffIdx >= newText.length || newText[diffIdx] != '\n') return newText
        val lineStart = newText.lastIndexOf('\n', startIndex = (diffIdx - 1).coerceAtLeast(0)) + 1
        val prevLine = newText.substring(lineStart, diffIdx)
        val indent = prevLine.takeWhile { it == ' ' || it == '\t' }
        val extra = if (prevLine.trimEnd().endsWith("{") || prevLine.trimEnd().endsWith(":")) {
            " ".repeat(_uiState.value.editorTabSize)
        } else ""
        val insertion = indent + extra
        if (insertion.isEmpty()) return newText
        return newText.substring(0, diffIdx + 1) + insertion + newText.substring(diffIdx + 1)
    }

    fun undo() {
        _uiState.update { s ->
            val list = s.tabs.toMutableList()
            val idx = s.activeTabIndex
            val tab = list.getOrNull(idx) ?: return@update s
            val prev = tab.undoStack.lastOrNull() ?: return@update s
            list[idx] = tab.copy(
                content = prev,
                undoStack = tab.undoStack.dropLast(1),
                redoStack = (tab.redoStack + tab.content).takeLast(50)
            )
            s.copy(tabs = list)
        }
    }

    fun redo() {
        _uiState.update { s ->
            val list = s.tabs.toMutableList()
            val idx = s.activeTabIndex
            val tab = list.getOrNull(idx) ?: return@update s
            val next = tab.redoStack.lastOrNull() ?: return@update s
            list[idx] = tab.copy(
                content = next,
                undoStack = (tab.undoStack + tab.content).takeLast(50),
                redoStack = tab.redoStack.dropLast(1)
            )
            s.copy(tabs = list)
        }
    }

    fun replaceAll(query: String, replacement: String) {
        if (query.isEmpty()) return
        val current = _uiState.value.content
        val updated = current.replace(query, replacement)
        if (updated != current) {
            onContentChange(updated)
            _uiState.update { it.copy(statusMessage = "Replaced occurrences of '$query'") }
        } else {
            _uiState.update { it.copy(statusMessage = "No matches found for '$query'") }
        }
    }

    fun saveLocalFileOnly() {
        val ws = localWorkspacePath ?: return
        val active = _uiState.value.activeTab ?: return
        viewModelScope.launch {
            localGitRepository.writeFile(ws, active.path, active.content)
                .onSuccess {
                    clearDraft(active.path)
                    _uiState.update { s ->
                        val list = s.tabs.toMutableList()
                        val idx = s.activeTabIndex
                        if (idx in list.indices) {
                            list[idx] = list[idx].copy(originalContent = active.content, isNewFile = false)
                        }
                        s.copy(tabs = list, statusMessage = "Saved ${active.fileName} to workspace")
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusMessage = err.message) }
                }
        }
    }

    fun commitAndPush(
        commitMessage: String,
        createNewBranch: Boolean,
        newBranchName: String,
        openPullRequest: Boolean
    ) {
        val state = _uiState.value
        val dirtyTabs = state.tabs.filter { it.hasUnsavedChanges && !it.isReadOnly }
        val targetTabs = dirtyTabs.ifEmpty { listOfNotNull(state.activeTab) }
        if (targetTabs.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCommitting = true, errorMessage = null) }
            if (isLocalMode && localWorkspacePath != null) {
                targetTabs.forEach { tab ->
                    localGitRepository.writeFile(localWorkspacePath, tab.path, tab.content)
                    localGitRepository.stageFile(localWorkspacePath, tab.path)
                }
                val settings = settingsRepository.observeSettings().first()
                localGitRepository.commit(
                    workspacePath = localWorkspacePath,
                    message = commitMessage,
                    authorName = settings.gitUserName,
                    authorEmail = settings.gitUserEmail
                ).onSuccess { sha ->
                    targetTabs.forEach { clearDraft(it.path) }
                    _uiState.update { s ->
                        val updatedTabs = s.tabs.map { t ->
                            t.copy(originalContent = t.content, isNewFile = false)
                        }
                        s.copy(
                            tabs = updatedTabs,
                            isCommitting = false,
                            showCommitSheet = false,
                            statusMessage = "Committed locally ($sha)"
                        )
                    }
                }.onFailure { err ->
                    _uiState.update { it.copy(isCommitting = false, statusMessage = err.message) }
                }
            } else {
                val request = CommitPushRequest(
                    owner = owner,
                    repo = repo,
                    baseBranch = state.branch,
                    targetBranch = if (createNewBranch) newBranchName.trim() else state.branch,
                    createNewBranch = createNewBranch,
                    commitMessage = commitMessage.trim(),
                    changes = targetTabs.map {
                        FileEditChange(path = it.path, newContent = it.content, deleteFile = false)
                    },
                    createPullRequest = createNewBranch && openPullRequest,
                    pullRequestTitle = commitMessage.trim()
                )
                repoRepository.commitAndPush(request)
                    .onSuccess { res ->
                        targetTabs.forEach { clearDraft(it.path) }
                        _uiState.update { s ->
                            val updatedTabs = s.tabs.map { t ->
                                t.copy(originalContent = t.content, isNewFile = false)
                            }
                            s.copy(
                                tabs = updatedTabs,
                                isCommitting = false,
                                showCommitSheet = false,
                                branch = res.branch,
                                statusMessage = buildString {
                                    append("Committed ${res.commitSha.take(7)} to ${res.branch}")
                                    if (res.pullRequestNumber != null) append(" • PR #${res.pullRequestNumber}")
                                }
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(isCommitting = false, statusMessage = err.message ?: "Commit failed")
                        }
                    }
            }
        }
    }

    fun deleteCurrentFile(commitMessage: String, onDeleted: () -> Unit) {
        val state = _uiState.value
        val active = state.activeTab ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isCommitting = true) }
            if (isLocalMode && localWorkspacePath != null) {
                localGitRepository.deleteFile(localWorkspacePath, active.path)
                    .onSuccess {
                        _uiState.update { it.copy(isCommitting = false, statusMessage = "Deleted ${active.path}") }
                        loadExplorer(state.explorerPath)
                        onDeleted()
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(isCommitting = false, statusMessage = err.message) }
                    }
            } else {
                val request = CommitPushRequest(
                    owner = owner,
                    repo = repo,
                    baseBranch = state.branch,
                    targetBranch = state.branch,
                    createNewBranch = false,
                    commitMessage = commitMessage.ifBlank { "Delete ${active.path}" },
                    changes = listOf(FileEditChange(path = active.path, newContent = null, deleteFile = true))
                )
                repoRepository.commitAndPush(request)
                    .onSuccess {
                        _uiState.update { it.copy(isCommitting = false, statusMessage = "Deleted ${active.path}") }
                        onDeleted()
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(isCommitting = false, statusMessage = err.message) }
                    }
            }
        }
    }

    fun loadExplorer(path: String) {
        viewModelScope.launch {
            if (isLocalMode && localWorkspacePath != null) {
                localGitRepository.listFiles(localWorkspacePath, path)
                    .onSuccess { entries ->
                        _uiState.update { it.copy(explorerPath = path, localFiles = entries) }
                    }
            } else {
                val branch = _uiState.value.branch.let { if (it == "HEAD") "main" else it }
                repoRepository.getContents(owner, repo, path, branch)
                    .onSuccess { items ->
                        _uiState.update { it.copy(explorerPath = path, remoteFiles = items) }
                    }
            }
        }
    }

    fun createLocalFileOrFolder(name: String, isDir: Boolean) {
        val ws = localWorkspacePath ?: return
        val parent = _uiState.value.explorerPath
        val rel = if (parent.isBlank()) name.trim() else "$parent/${name.trim()}"
        viewModelScope.launch {
            localGitRepository.createFileOrDir(ws, rel, isDir)
                .onSuccess {
                    loadExplorer(parent)
                    if (!isDir) openFileTab(rel)
                }
                .onFailure { err -> _uiState.update { it.copy(statusMessage = err.message) } }
        }
    }

    fun setExplorerVisible(visible: Boolean) {
        _uiState.update { it.copy(showExplorerSheet = visible) }
    }

    fun setCommitSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCommitSheet = visible) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun draftFileFor(path: String): File {
        val key = "${owner}_${repo}_${rawBranch}_$path".replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(context.filesDir, "editor_drafts").apply { mkdirs() }
        return File(dir, "$key.draft")
    }

    private fun saveDraftAsync(path: String, content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { draftFileFor(path).writeText(content, Charsets.UTF_8) }
        }
    }

    private suspend fun loadDraftIfNewer(path: String): String? = withContext(Dispatchers.IO) {
        val f = draftFileFor(path)
        if (f.exists() && f.length() > 0) runCatching { f.readText(Charsets.UTF_8) }.getOrNull() else null
    }

    private fun clearDraft(path: String) {
        runCatching { draftFileFor(path).delete() }
    }
}
