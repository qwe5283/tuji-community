package com.xiaohongshu.app.feature.search

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaohongshu.app.core.interact.InteractionStore
import com.xiaohongshu.app.core.list.PagedList
import com.xiaohongshu.app.core.list.PagedState
import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.ui.ToastController
import com.xiaohongshu.app.data.local.SearchHistoryStore
import com.xiaohongshu.app.data.local.SessionManager
import com.xiaohongshu.app.data.repo.PostRepository
import com.xiaohongshu.app.data.repo.UserRepository
import com.xiaohongshu.app.domain.model.Note
import com.xiaohongshu.app.domain.model.UserBrief
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(

    val query: String = "",

    val history: List<String> = emptyList(),

    val hotKeywords: List<String> = emptyList(),
)

class SearchViewModel(
    private val posts: PostRepository,
    private val history: SearchHistoryStore,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _history = MutableStateFlow<List<String>>(emptyList())
    private val _hotKeywords = MutableStateFlow<List<String>>(emptyList())

    val state: StateFlow<SearchUiState> = combine(_query, _history, _hotKeywords) { query, history, hot ->
        SearchUiState(query = query, history = history, hotKeywords = hot)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = SearchUiState(),
    )

    init {
        viewModelScope.launch {
            history.history.collect { _history.value = it }
        }
        viewModelScope.launch {
            when (val result = posts.hotKeywords()) {
                is ApiResult.Ok -> _hotKeywords.value = result.data

                else -> Unit
            }
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun recordSearch(keyword: String) {
        viewModelScope.launch { history.add(keyword) }
    }

    fun clearHistory() {
        viewModelScope.launch { history.clear() }
    }
}

data class SearchResultUiState(

    val keyword: String = "",

    val query: String = "",

    val filter: SearchResultFilter = SearchResultFilter.ALL,

    val page: PagedState<Note> = PagedState(),

    val notes: List<Note> = emptyList(),

    val userPage: PagedState<UserBrief> = PagedState(),

    val followedUserIds: Set<Long> = emptySet(),

    val selfId: Long = 0,
) {

    val showsNotes: Boolean get() = filter != SearchResultFilter.USER
}

class SearchResultViewModel(
    private val posts: PostRepository,
    private val users: UserRepository,
    private val history: SearchHistoryStore,
    private val interactions: InteractionStore,
    private val session: SessionManager,
    initialKeyword: String,
    toasts: ToastController,
) : ViewModel() {

    private val _keyword = MutableStateFlow(initialKeyword)
    private val _query = MutableStateFlow(initialKeyword)
    private val _filter = MutableStateFlow(SearchResultFilter.ALL)

    val allGrid = LazyStaggeredGridState()

    private val allNotes = PagedList<Note>(
        keyOf = { it.id },
        toasts = toasts,
        fetch = { page, size ->
            posts.feed(page = page, pageSize = size, keyword = keywordOrNull())
        },
    )

    private val userRows = PagedList<UserBrief>(
        keyOf = { it.id },
        toasts = toasts,
        fetch = { page, size -> users.searchUsers(_keyword.value, page, size) },
    )

    private val loadedKeyword = mutableMapOf<SearchResultFilter, String>()

    val state: StateFlow<SearchResultUiState> = run {
        val meta = combine(_keyword, _query, _filter) { keyword, query, filter -> Triple(keyword, query, filter) }
        val tabs = combine(allNotes.state, userRows.state) { all, userState ->
            Pair(all, userState)
        }

        combine(meta, tabs, interactions.noteOverrides, interactions.followOverrides, session.state) { (keyword, query, filter), (all, userPage), _, follows, sessionState ->
            val notesPage = all
            SearchResultUiState(
                keyword = keyword,
                query = query,
                filter = filter,
                page = notesPage,
                notes = interactions.mergeAll(notesPage.items),
                userPage = userPage,
                followedUserIds = userPage.items
                    .filter { interactions.followedOf(it.id, it.followed) }
                    .map { it.id }
                    .toSet(),
                selfId = if (sessionState.loggedIn) sessionState.user.id else 0L,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = SearchResultUiState(
            keyword = initialKeyword,
            query = initialKeyword,
            page = PagedState(loading = true),
        ),
    )

    init {
        viewModelScope.launch {
            posts.changes.collect {
                kotlin.collections.listOf(allNotes).filter { it.state.value.loaded || it.state.value.loading }
                    .forEach { list -> launch { list.refresh() } }
            }
        }
    }

    init {

        if (initialKeyword.isNotBlank()) {
            viewModelScope.launch { load(SearchResultFilter.ALL) }
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun submit() {
        val keyword = _query.value.trim()
        if (keyword.isEmpty()) return
        _keyword.value = keyword

        loadedKeyword.clear()
        viewModelScope.launch {
            history.add(keyword)
            load(_filter.value)
        }
    }

    fun selectFilter(filter: SearchResultFilter) {
        if (_filter.value == filter) return
        _filter.value = filter
        if (_keyword.value.isNotBlank() && loadedKeyword[filter] != _keyword.value) {
            viewModelScope.launch { load(filter) }
        }
    }

    fun retry() {
        viewModelScope.launch { paged(_filter.value).retry() }
    }

    fun loadMore() {
        viewModelScope.launch { paged(_filter.value).loadMore() }
    }

    fun toggleLike(note: Note) {
        val raw = rawNoteOf(note.id) ?: note
        interactions.toggleLike(raw)
    }

    private fun rawNoteOf(id: Long): Note? =
        allNotes.state.value.items.firstOrNull { it.id == id }

    fun toggleFollow(user: UserBrief) {
        interactions.toggleFollow(user.id, user.followed)
    }

    private suspend fun load(filter: SearchResultFilter) {
        loadedKeyword[filter] = _keyword.value
        paged(filter).refresh()
    }

    private fun paged(filter: SearchResultFilter): PagedList<*> = when (filter) {
        SearchResultFilter.ALL -> allNotes
        SearchResultFilter.USER -> userRows
    }

    private fun keywordOrNull(): String? = _keyword.value.ifBlank { null }
}

private const val STOP_TIMEOUT_MS = 5_000L
