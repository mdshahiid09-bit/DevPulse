package com.devpulse.app.presentation.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.domain.model.CommitPushRequest
import com.devpulse.domain.model.FileEditChange
import com.devpulse.domain.repository.RepoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URLDecoder
import javax.inject.Inject

data class CodeEditorUiState(
    val filePath: String = "",
    val branch: String = "main",
    val content: String = "",
    val originalContent: String = "",
    val targetLine: Int = 1,
    val isLoading: Boolean = true,
    val isBinary: Boolean = false,
    val isNewFile: Boolean = false,
    val isCommitting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val showCommitSheet: Boolean = false,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
) {
    val hasUnsavedChanges: Boolean get() = content != originalContent || isNewFile
}

@HiltViewModel
class CodeEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repoRepository: RepoRepository
) : ViewModel() {

    val owner: String = checkNotNull(savedStateHandle["owner"])
    val repo: String = checkNotNull(savedStateHandle["repo"])
    private val rawBranch: String = URLDecoder.decode(checkNotNull(savedStateHandle["branch"]), "UTF-8")
    private val encodedPath: String = checkNotNull(savedStateHandle["path"])
    private val startLine: Int = savedStateHandle["line"] ?: 1

    private val decodedPath: String = URLDecoder.decode(encodedPath, "UTF-8")

    private val _uiState = MutableStateFlow(
        CodeEditorUiState(
            filePath = decodedPath,
            branch = rawBranch,
            targetLine = startLine
        )
    )
    val uiState: StateFlow<CodeEditorUiState> = _uiState.asStateFlow()

    init {
        loadFile()
    }

    fun loadFile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val resolvedBranch = if (rawBranch == "HEAD") {
                repoRepository.getRepository(owner, repo).getOrNull()?.defaultBranch ?: "main"
            } else {
                rawBranch
            }
            _uiState.update { it.copy(branch = resolvedBranch) }
            repoRepository.getFileContent(owner, repo, decodedPath, resolvedBranch)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            content = res.content,
                            originalContent = res.content,
                            isBinary = res.isBinary,
                            isNewFile = false
                        )
                    }
                }
                .onFailure { err ->
                    val isNotFound = err.message?.contains("404") == true
                    if (isNotFound) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                content = "",
                                originalContent = "",
                                isNewFile = true
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(isLoading = false, errorMessage = err.message ?: "Failed to load file")
                        }
                    }
                }
        }
    }

    fun onContentChange(newText: String) {
        _uiState.update { state ->
            if (newText == state.content) state
            else state.copy(
                content = newText,
                undoStack = (state.undoStack + state.content).takeLast(40),
                redoStack = emptyList()
            )
        }
    }

    fun undo() {
        _uiState.update { state ->
            val prev = state.undoStack.lastOrNull() ?: return@update state
            state.copy(
                content = prev,
                undoStack = state.undoStack.dropLast(1),
                redoStack = state.redoStack + state.content
            )
        }
    }

    fun redo() {
        _uiState.update { state ->
            val next = state.redoStack.lastOrNull() ?: return@update state
            state.copy(
                content = next,
                redoStack = state.redoStack.dropLast(1),
                undoStack = state.undoStack + state.content
            )
        }
    }

    fun replaceAll(find: String, replace: String) {
        if (find.isEmpty()) return
        onContentChange(_uiState.value.content.replace(find, replace))
        _uiState.update { it.copy(statusMessage = "Replaced occurrences of \"$find\"") }
    }

    fun setCommitSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCommitSheet = visible) }
    }

    fun commitAndPush(
        message: String,
        description: String,
        newBranchName: String?,
        createPr: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCommitting = true, errorMessage = null) }
            val state = _uiState.value
            repoRepository.commitAndPush(
                CommitPushRequest(
                    owner = owner,
                    repo = repo,
                    branch = state.branch,
                    newBranchName = newBranchName?.takeIf { it.isNotBlank() },
                    commitMessage = message,
                    commitDescription = description,
                    changes = listOf(FileEditChange(path = state.filePath, content = state.content, delete = false)),
                    createPullRequest = createPr
                )
            ).onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isCommitting = false,
                        showCommitSheet = false,
                        originalContent = it.content,
                        isNewFile = false,
                        branch = result.branch,
                        statusMessage = buildString {
                            append("Pushed commit ${result.commitSha.take(7)} to ${result.branch}")
                            if (result.pullRequestNumber != null) {
                                append(" • Opened PR #${result.pullRequestNumber}")
                            }
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCommitting = false,
                        statusMessage = err.message ?: "Commit & Push failed"
                    )
                }
            }
        }
    }

    fun deleteFile(commitMessage: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCommitting = true) }
            repoRepository.commitAndPush(
                CommitPushRequest(
                    owner = owner,
                    repo = repo,
                    branch = _uiState.value.branch,
                    commitMessage = commitMessage.ifBlank { "Delete ${_uiState.value.filePath}" },
                    changes = listOf(FileEditChange(path = _uiState.value.filePath, content = "", delete = true))
                )
            ).onSuccess {
                _uiState.update { it.copy(isCommitting = false) }
                onDeleted()
            }.onFailure { err ->
                _uiState.update { it.copy(isCommitting = false, statusMessage = err.message) }
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
