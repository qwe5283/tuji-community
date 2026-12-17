package com.xiaohongshu.app.feature.home

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaohongshu.app.core.interact.InteractionStore
import com.xiaohongshu.app.core.list.PagedList
import com.xiaohongshu.app.core.list.PagedState
import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.map
import com.xiaohongshu.app.core.ui.ToastController
import com.xiaohongshu.app.data.local.SessionManager
import com.xiaohongshu.app.data.repo.PostRepository
import com.xiaohongshu.app.domain.model.Note
import com.xiaohongshu.app.domain.model.Paged
import com.xiaohongshu.app.domain.model.UserBrief
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeTab { DISCOVER, FOLLOWING }

data class HomeUiState(
    val tab: HomeTab = HomeTab.DISCOVER,
    val discover: PagedState<Note> = PagedState(),
    val following: PagedState<Note> = PagedState(),

    val discoverNotes: List<Note> = emptyList(),
    val followingNotes: List<Note> = emptyList(),
    val followingAuthors: List<UserBrief> = emptyList(),
) {

    val page: PagedState<Note> get() = if (tab == HomeTab.DISCOVER) discover else following

    val notes: List<Note> get() = if (tab == HomeTab.DISCOVER) discoverNotes else followingNotes
}

class HomeViewModel(
    private val posts: PostRepository,
    private val interactions: InteractionStore,
    private val session: SessionManager,
    toasts: ToastController,
) : ViewModel() {

    private val _tab = MutableStateFlow(HomeTab.DISCOVER)
    private val followingAuthors = MutableStateFlow<List<UserBrief>>(emptyList())
    private var followingRefreshVersion = 0L

    val discoverGrid = LazyStaggeredGridState()
    val followingGrid = LazyStaggeredGridState()

    private val discover = PagedList<Note>(
        keyOf = { it.id },
        toasts = toasts,
        fetch = { page, size -> posts.feed(page = page, pageSize = size) },
    )

    private val following = PagedList<Note>(
        keyOf = { it.id },
        toasts = toasts,
        fetch = { page, size -> fetchFollowingPage(page, size) },
    )

    private var discoverLoaded = false
    private var followingLoaded = false

    private var resumes = 0

    private var sessionReady = false

    val state: StateFlow<HomeUiState> = combine(
        _tab,
        discover.state,
        following.state,
        interactions.noteOverrides,
    ) { tab, discoverState, followingState, _ ->
        HomeUiState(
            tab = tab,
            discover = discoverState,
            following = followingState,
            discoverNotes = interactions.mergeAll(discoverState.items),
            followingNotes = interactions.mergeAll(followingState.items),
        )
    }.combine(followingAuthors) { uiState, authors ->
        uiState.copy(followingAuthors = authors)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = HomeUiState(discover = PagedState(loading = true)),
    )

    init {
        viewModelScope.launch {
            posts.changes.collect {
                kotlin.collections.listOf(discover, following).filter { it.state.value.loaded || it.state.value.loading }
                    .forEach { list -> launch { list.refresh() } }
            }
        }
    }

    init {

        viewModelScope.launch {
            session.state
                .map { if (it.loggedIn) it.user.id else null }
                .distinctUntilChanged()
                .collect { if (sessionReady) onSessionChanged() else sessionReady = true }
        }
    }

    fun selectTab(tab: HomeTab) {
        if (_tab.value == tab) {
            if (tab == HomeTab.FOLLOWING && !session.isLoggedIn) return
            val list = currentList()
            if (list.state.value.loading) return
            val grid = if (tab == HomeTab.DISCOVER) discoverGrid else followingGrid
            if (list.state.value.hasContent) viewModelScope.launch { grid.scrollToItem(0) }
            viewModelScope.launch { list.refresh() }
            return
        }
        _tab.value = tab
        if (tab == HomeTab.FOLLOWING && followingLoaded) {
            refreshFollowing()
        } else {
            ensureLoaded()
        }
    }

    fun ensureLoaded() {
        when (_tab.value) {
            HomeTab.DISCOVER -> {
                if (discoverLoaded) return
                discoverLoaded = true
                viewModelScope.launch { discover.refresh() }
            }

            HomeTab.FOLLOWING -> {
                if (!session.isLoggedIn) {

                    following.resetTo(emptyList())
                    return
                }
                if (followingLoaded) return
                followingLoaded = true
                viewModelScope.launch { following.refresh() }
            }
        }
    }

    fun retry() {
        val list = currentList()
        viewModelScope.launch { list.retry() }
    }

    fun loadMore() {
        val list = currentList()
        viewModelScope.launch { list.loadMore() }
    }

    private suspend fun fetchFollowingPage(
        page: Int,
        pageSize: Int,
        prependFreshNotes: Boolean = false,
    ): ApiResult<Paged<Note>> {
        val version = if (page == 1) ++followingRefreshVersion else followingRefreshVersion
        val userId = session.currentUserId
        return posts.followingFeed(page, pageSize).map { feed ->

            if (page == 1 && version == followingRefreshVersion &&
                session.isLoggedIn && session.currentUserId == userId
            ) {
                followingAuthors.value = feed.followingAuthors
                if (prependFreshNotes) {
                    if (feed.notes.items.isEmpty()) {
                        following.resetTo(emptyList())
                    } else {
                        following.mutate { it.prependFresh(feed.notes.items) }
                    }
                }
            }
            feed.notes
        }
    }

    fun toggleLike(displayed: Note) {
        val raw = rawNoteOf(displayed.id) ?: displayed
        interactions.toggleLike(raw)
    }

    private fun rawNoteOf(id: Long): Note? =
        discover.state.value.items.firstOrNull { it.id == id }
            ?: following.state.value.items.firstOrNull { it.id == id }

    fun onResumed() {
        if (resumes++ == 0) return // 首次与 ensureLoaded 的首刷重合
        when (_tab.value) {
            HomeTab.DISCOVER -> viewModelScope.launch {
                val result = posts.feed(page = 1, pageSize = PagedList.DEFAULT_PAGE_SIZE)
                if (result is ApiResult.Ok) {
                    discover.mutate { existing -> existing.prependFresh(result.data.items) }
                }
            }
            HomeTab.FOLLOWING -> refreshFollowing()
        }
    }

    private fun refreshFollowing() {
        if (!session.isLoggedIn || !followingLoaded || following.state.value.loading) return
        viewModelScope.launch {
            if (following.state.value.hasContent) {
                fetchFollowingPage(1, PagedList.DEFAULT_PAGE_SIZE, prependFreshNotes = true)
            } else {
                following.refresh()
            }
        }
    }

    private fun currentList(): PagedList<Note> =
        if (_tab.value == HomeTab.DISCOVER) discover else following

    private fun onSessionChanged() {
        followingLoaded = false
        followingRefreshVersion++
        followingAuthors.value = emptyList()
        following.resetTo(emptyList())
        viewModelScope.launch { discover.refresh() }
        ensureLoaded()
    }

    private companion object {

        const val STOP_TIMEOUT_MS = 5_000L
    }
}

private fun List<Note>.prependFresh(fresh: List<Note>): List<Note> =
    (fresh + this).distinctBy { it.id }
