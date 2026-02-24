package com.example.stackexchange.presentation.search

import androidx.lifecycle.viewModelScope
import com.example.stackexchange.data.repository.UserRepository
import com.example.stackexchange.presentation.base.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val userRepository: UserRepository
) : BaseViewModel<SearchIntent, SearchState, SearchEffect>() {

    override fun createInitialState(): SearchState = SearchState()

    init {
        loadUsers()
    }

    override fun handleIntent(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.UpdateQuery -> {
                setState { copy(query = intent.query, error = null) }
            }
            is SearchIntent.Search -> {
                val query = state.value.query.trim()
                loadUsers(query.ifBlank { null })
            }
            is SearchIntent.LoadMore -> {
                if (!state.value.isLoadingMore && state.value.hasMore) {
                    loadMoreUsers()
                }
            }
        }
    }

    private fun loadUsers(name: String? = null) {
        viewModelScope.launch {
            setState { copy(isLoading = true, error = null, currentPage = 1) }
            userRepository.getUsers(name, page = 1)
                .onSuccess { page ->
                    setState {
                        copy(
                            users = page.users,
                            isLoading = false,
                            hasMore = page.hasMore,
                            currentPage = 1,
                            error = if (page.users.isEmpty()) "No users found" else null
                        )
                    }
                }
                .onFailure { exception ->
                    setState {
                        copy(
                            isLoading = false,
                            error = exception.message ?: "An error occurred"
                        )
                    }
                    sendEffect(SearchEffect.ShowError(exception.message ?: "An error occurred"))
                }
        }
    }

    private fun loadMoreUsers() {
        val currentState = state.value
        val nextPage = currentState.currentPage + 1
        val query = currentState.query.trim().ifBlank { null }

        viewModelScope.launch {
            setState { copy(isLoadingMore = true) }
            userRepository.getUsers(query, page = nextPage)
                .onSuccess { page ->
                    setState {
                        copy(
                            users = users + page.users,
                            isLoadingMore = false,
                            hasMore = page.hasMore,
                            currentPage = nextPage
                        )
                    }
                }
                .onFailure { exception ->
                    setState { copy(isLoadingMore = false) }
                    sendEffect(SearchEffect.ShowError(exception.message ?: "An error occurred"))
                }
        }
    }
}
