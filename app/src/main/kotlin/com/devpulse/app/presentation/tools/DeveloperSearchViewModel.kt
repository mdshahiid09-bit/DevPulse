package com.devpulse.app.presentation.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.domain.model.CodeSearchItem
import com.devpulse.domain.model.GitHubUserSearchItem
import com.devpulse.domain.model.Repository
import com.devpulse.domain.repository.DeveloperToolsRepository
import com.devpulse.domain.repository.RepoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SearchCategory { REPOS, USERS, CODE }

data class DeveloperSearchUiState(
    val query: String = "",
    val category: SearchCategory = SearchCategory.REPOS,
    val repos: List<Repository> = emptyList(),
    val users: List<GitHubUserSearchItem> = emptyList(),
    val codeItems: List<CodeSearchItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class DeveloperSearchViewModel @Inject constructor(
    private val repoRepository: RepoRepository,
    private val devToolsRepository: DeveloperToolsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeveloperSearchUiState())
    val uiState: StateFlow<DeveloperSearchUiState> = _uiState.asStateFlow()

    fun onQueryChange(q: String) {
        _uiState.update { it.copy(query = q, errorMessage = null) }
    }

    fun selectCategory(category: SearchCategory) {
        _uiState.update { it.copy(category = category, errorMessage = null) }
        if (_uiState.value.query.isNotBlank()) search()
    }

    fun search() {
        val q = _uiState.value.query.trim()
        if (q.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (_uiState.value.category) {
                SearchCategory.REPOS -> {
                    repoRepository.searchRepositories(q)
                        .onSuccess { list -> _uiState.update { it.copy(isLoading = false, repos = list) } }
                        .onFailure { err -> _uiState.update { it.copy(isLoading = false, errorMessage = err.message) } }
                }
                SearchCategory.USERS -> {
                    devToolsRepository.searchUsers(q)
                        .onSuccess { list -> _uiState.update { it.copy(isLoading = false, users = list) } }
                        .onFailure { err -> _uiState.update { it.copy(isLoading = false, errorMessage = err.message) } }
                }
                SearchCategory.CODE -> {
                    devToolsRepository.searchCode(q)
                        .onSuccess { list -> _uiState.update { it.copy(isLoading = false, codeItems = list) } }
                        .onFailure { err -> _uiState.update { it.copy(isLoading = false, errorMessage = err.message) } }
                }
            }
        }
    }
}
