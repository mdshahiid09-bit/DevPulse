package com.devpulse.app.presentation.repos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.core.network.NetworkMonitor
import com.devpulse.domain.model.AsyncState
import com.devpulse.domain.model.CreateRepoRequest
import com.devpulse.domain.model.RepoFilter
import com.devpulse.domain.model.RepoSort
import com.devpulse.domain.model.RepoVisibility
import com.devpulse.domain.model.Repository
import com.devpulse.domain.repository.AuthRepository
import com.devpulse.domain.repository.RepoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReposUiOptions(
    val searchQuery: String = "",
    val globalSearchMode: Boolean = false,
    val filter: RepoFilter = RepoFilter.ALL,
    val sort: RepoSort = RepoSort.UPDATED,
    val showCreateSheet: Boolean = false,
    val isCreating: Boolean = false,
    val actionMessage: String? = null
)

@HiltViewModel
class ReposViewModel @Inject constructor(
    private val repoRepository: RepoRepository,
    private val authRepository: AuthRepository,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private val _options = MutableStateFlow(ReposUiOptions())
    val options: StateFlow<ReposUiOptions> = _options.asStateFlow()

    private val _rawRepos = MutableStateFlow<AsyncState<List<Repository>>>(AsyncState.Loading)

    val reposState: StateFlow<AsyncState<List<Repository>>> = combine(
        _rawRepos,
        _options,
        authRepository.observeActiveAccount()
    ) { state, opts, account ->
        when (state) {
            is AsyncState.Success -> {
                val q = opts.searchQuery.trim().lowercase()
                val filtered = state.data.filter { repo ->
                    val matchesQuery = q.isBlank() ||
                        repo.fullName.lowercase().contains(q) ||
                        (repo.description?.lowercase()?.contains(q) == true) ||
                        (repo.language?.lowercase()?.contains(q) == true)

                    val matchesFilter = when (opts.filter) {
                        RepoFilter.ALL -> true
                        RepoFilter.OWNER -> repo.ownerLogin.equals(account?.login, ignoreCase = true)
                        RepoFilter.PUBLIC -> !repo.isPrivate
                        RepoFilter.PRIVATE -> repo.isPrivate
                        RepoFilter.STARRED -> repo.isStarred || repo.starsCount > 0
                        RepoFilter.FORKS -> repo.isFork
                    }
                    matchesQuery && matchesFilter
                }.let { list ->
                    when (opts.sort) {
                        RepoSort.UPDATED -> list.sortedByDescending { it.updatedAt }
                        RepoSort.STARS -> list.sortedByDescending { it.starsCount }
                        RepoSort.NAME -> list.sortedBy { it.name.lowercase() }
                    }
                }
                if (filtered.isEmpty()) {
                    AsyncState.Empty(
                        title = "No matching repositories",
                        message = if (q.isNotBlank()) "Try clearing your search or switch to Global GitHub Search." else "Create a new repository or pull to refresh.",
                        actionLabel = "Create Repository"
                    )
                } else {
                    state.copy(data = filtered)
                }
            }
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AsyncState.Loading)

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val prev = _rawRepos.value
            if (prev is AsyncState.Success) {
                _rawRepos.value = prev.copy(isRefreshing = true)
            } else {
                _rawRepos.value = AsyncState.Loading
            }

            val cached = repoRepository.observeCachedRepositories().first()
            val opts = _options.value
            val result = if (opts.globalSearchMode && opts.searchQuery.isNotBlank()) {
                repoRepository.searchRepositories(opts.searchQuery.trim())
            } else {
                repoRepository.fetchRepositories(perPage = 60)
            }

            result.onSuccess { repos ->
                _rawRepos.value = if (repos.isEmpty()) {
                    AsyncState.Empty("No Repositories", "Tap + New Repo to create your first repository.", "New Repository")
                } else {
                    AsyncState.Success(repos, isRefreshing = false, isFromCache = false)
                }
            }.onFailure { err ->
                if (cached.isNotEmpty() && !opts.globalSearchMode) {
                    _rawRepos.value = AsyncState.Success(cached, isRefreshing = false, isFromCache = true)
                } else {
                    _rawRepos.value = AsyncState.Error(
                        message = err.message ?: "Failed to load repositories",
                        details = err.stackTraceToString(),
                        isOffline = !isOnline.value
                    )
                }
            }
        }
    }

    fun onSearchChange(q: String) {
        _options.update { it.copy(searchQuery = q) }
    }

    fun toggleGlobalSearch(enabled: Boolean) {
        _options.update { it.copy(globalSearchMode = enabled) }
        refresh()
    }

    fun selectFilter(filter: RepoFilter) {
        _options.update { it.copy(filter = filter) }
    }

    fun selectSort(sort: RepoSort) {
        _options.update { it.copy(sort = sort) }
    }

    fun setCreateSheetVisible(visible: Boolean) {
        _options.update { it.copy(showCreateSheet = visible) }
    }

    fun clearMessage() {
        _options.update { it.copy(actionMessage = null) }
    }

    fun createRepository(
        name: String,
        description: String,
        visibility: RepoVisibility,
        autoInit: Boolean,
        gitignore: String?,
        license: String?,
        onCreated: (Repository) -> Unit
    ) {
        if (name.isBlank()) {
            _options.update { it.copy(actionMessage = "Repository name is required") }
            return
        }
        viewModelScope.launch {
            _options.update { it.copy(isCreating = true) }
            repoRepository.createRepository(
                CreateRepoRequest(
                    name = name,
                    description = description,
                    visibility = visibility,
                    autoInit = autoInit,
                    gitignoreTemplate = gitignore,
                    licenseTemplate = license
                )
            ).onSuccess { created ->
                _options.update {
                    it.copy(
                        isCreating = false,
                        showCreateSheet = false,
                        actionMessage = "Created ${created.fullName} (${created.visibility.name.lowercase()})"
                    )
                }
                refresh()
                onCreated(created)
            }.onFailure { err ->
                _options.update {
                    it.copy(
                        isCreating = false,
                        actionMessage = err.message ?: "Failed to create repository"
                    )
                }
            }
        }
    }
}
