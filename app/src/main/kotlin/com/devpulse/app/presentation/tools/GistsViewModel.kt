package com.devpulse.app.presentation.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.core.network.NetworkMonitor
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.GistInfo
import com.devpulse.domain.repository.DeveloperToolsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GistsUiState(
    val state: AsyncState<List<GistInfo>> = AsyncState.Loading,
    val selectedGist: GistInfo? = null,
    val showCreateSheet: Boolean = false,
    val isRefreshing: Boolean = false,
    val isBusy: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class GistsViewModel @Inject constructor(
    private val devToolsRepository: DeveloperToolsRepository,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val _uiState = MutableStateFlow(GistsUiState())
    val uiState: StateFlow<GistsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh(isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isPullRefresh && it.state is AsyncState.Success) {
                    it.copy(isRefreshing = true)
                } else {
                    it.copy(state = AsyncState.Loading)
                }
            }
            devToolsRepository.getGists(page = 1)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            state = if (list.isEmpty()) {
                                AsyncState.Empty("No Gists Yet", "Create a public or secret gist to share snippets.")
                            } else {
                                AsyncState.Success(list)
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            state = AsyncState.Error(err.message ?: "Failed to load gists", isOffline = !isOnline.value)
                        )
                    }
                }
        }
    }

    fun openGist(gist: GistInfo) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedGist = gist, isBusy = true) }
            devToolsRepository.getGist(gist.id)
                .onSuccess { full -> _uiState.update { it.copy(selectedGist = full, isBusy = false) } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) } }
        }
    }

    fun closeGist() {
        _uiState.update { it.copy(selectedGist = null) }
    }

    fun setCreateSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCreateSheet = visible) }
    }

    fun createGist(description: String, filename: String, content: String, isPublic: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            devToolsRepository.createGist(description, isPublic, filename, content)
                .onSuccess { created ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            showCreateSheet = false,
                            snackbarMessage = "Created Gist ${created.files.firstOrNull()?.filename ?: ""}"
                        )
                    }
                    refresh(isPullRefresh = true)
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) } }
        }
    }

    fun deleteGist(gistId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            devToolsRepository.deleteGist(gistId)
                .onSuccess {
                    _uiState.update {
                        it.copy(isBusy = false, selectedGist = null, snackbarMessage = "Gist deleted")
                    }
                    refresh(isPullRefresh = true)
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) } }
        }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
