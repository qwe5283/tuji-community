package com.xiaohongshu.app.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.list.PagedState
import com.xiaohongshu.app.core.list.rememberNearBottom
import com.xiaohongshu.app.core.ui.PostWaterfall
import com.xiaohongshu.app.core.ui.XhsListFooter
import com.xiaohongshu.app.core.ui.XhsListStateHost
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.di.appViewModel
import com.xiaohongshu.app.domain.model.Note
import com.xiaohongshu.app.domain.model.UserBrief
import com.xiaohongshu.app.navigation.AppNavigator

@Composable
fun SearchRoute(navigator: AppNavigator) {
    val vm: SearchViewModel = appViewModel {
        SearchViewModel(posts = it.postRepository, history = it.searchHistoryStore)
    }
    val state by vm.state.collectAsStateWithLifecycle()

    SearchScreen(
        state = state,
        onQueryChange = vm::onQueryChange,
        onSubmit = { raw ->
            val keyword = raw.trim()
            if (keyword.isNotEmpty()) {
                vm.recordSearch(keyword)
                navigator.toSearchResult(keyword)
            }
        },
        onClearHistory = vm::clearHistory,
        onBack = navigator::back,
    )
}

@Composable
private fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(XhsColor.Bg)
            .navigationBarsPadding(),
    ) {
        SearchInputRow(
            query = state.query,
            onQueryChange = onQueryChange,
            onSubmit = { onSubmit(state.query) },
            onBack = onBack,
            modifier = Modifier.statusBarsPadding(),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.pagePadding),
        ) {

            SearchHistorySection(
                history = state.history,
                onPick = onSubmit,
                onClear = onClearHistory,
            )
            HotKeywordSection(
                keywords = state.hotKeywords,
                onPick = onSubmit,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = Dimens.pagePadding, vertical = Dimens.s16),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Text(
                text = "输入关键词并搜索，结果将显示在这里",
                style = XhsType.body,
                color = XhsColor.Text3,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun SearchResultRoute(
    navigator: AppNavigator,
    keyword: String,
) {
    val container = LocalAppContainer.current
    val vm: SearchResultViewModel = appViewModel { appContainer ->
        SearchResultViewModel(
            posts = appContainer.postRepository,
            users = appContainer.userRepository,
            history = appContainer.searchHistoryStore,
            interactions = appContainer.interactionStore,
            session = appContainer.sessionManager,
            initialKeyword = keyword,
            toasts = appContainer.toastController,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()

    SearchResultScreen(
        state = state,
        allGrid = vm.allGrid,
        onQueryChange = vm::onQueryChange,
        onSubmit = vm::submit,
        onFilterSelect = vm::selectFilter,
        onBack = navigator::back,
        onNoteClick = navigator::toNoteDetail,
        onAuthorClick = navigator::toUserProfile,
        onUserClick = navigator::toUserProfile,

        onLikeClick = { note ->
            if (!container.loginGate.runOrDefer { vm.toggleLike(note) }) navigator.toLogin()
        },

        onFollowToggle = { user ->
            if (!container.loginGate.runOrDefer { vm.toggleFollow(user) }) navigator.toLogin()
        },
        onRetry = vm::retry,
        onLoadMore = vm::loadMore,
    )
}

@Composable
private fun SearchResultScreen(
    state: SearchResultUiState,
    allGrid: LazyStaggeredGridState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onFilterSelect: (SearchResultFilter) -> Unit,
    onBack: () -> Unit,
    onNoteClick: (Long) -> Unit,
    onAuthorClick: (Long) -> Unit,
    onUserClick: (Long) -> Unit,
    onLikeClick: (Note) -> Unit,
    onFollowToggle: (UserBrief) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {

    val grid = allGrid

    LaunchedEffect(state.keyword, state.filter) {
        if (state.keyword.isNotBlank() && state.showsNotes) grid.scrollToItem(0)
    }

    StaggeredLoadMoreEffect(
        gridState = grid,
        enabled = state.showsNotes && state.page.hasContent && !state.page.endReached,
        onLoadMore = onLoadMore,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(XhsColor.Bg)
            .navigationBarsPadding(),
    ) {
        SearchInputRow(
            query = state.query,
            onQueryChange = onQueryChange,
            onSubmit = onSubmit,
            onBack = onBack,
            filter = state.filter,
            onFilterSelect = onFilterSelect,
            modifier = Modifier.statusBarsPadding(),
        )

        Box(modifier = Modifier.weight(1f).background(XhsColor.WaterfallBg)) {
            if (state.showsNotes) {
                XhsListStateHost(
                    state = state.page,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize(),

                    emptyText = "暂无相关内容，换个关键词试试",
                ) {
                    PostWaterfall(
                        notes = state.notes,
                        listState = grid,
                        onNoteClick = { note -> onNoteClick(note.id) },
                        onAuthorClick = onAuthorClick,
                        onLikeClick = onLikeClick,
                        contentPadding = PaddingValues(
                            start = Dimens.waterfallMargin,
                            end = Dimens.waterfallMargin,
                            top = Dimens.s0,
                            bottom = Dimens.waterfallMargin
                        ),
                        footer = { XhsListFooter(state = state.page) },
                    )
                }
            } else {
                SearchUserList(
                    state = state.userPage,
                    followedIds = state.followedUserIds,
                    selfId = state.selfId,
                    onUserClick = onUserClick,
                    onFollowToggle = onFollowToggle,
                    onRetry = onRetry,
                    onLoadMore = onLoadMore,
                )
            }

        }
    }
}

@Composable
private fun SearchUserList(
    state: PagedState<UserBrief>,
    followedIds: Set<Long>,
    selfId: Long,
    onUserClick: (Long) -> Unit,
    onFollowToggle: (UserBrief) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    val nearBottom = rememberNearBottom(listState)
    LaunchedEffect(nearBottom, state.endReached, state.items.size) {
        if (nearBottom) onLoadMore()
    }

    Box(modifier = modifier.fillMaxSize()) {
        XhsListStateHost(
            state = state,
            onRetry = onRetry,
            modifier = Modifier.fillMaxSize(),
            emptyText = "暂无相关用户，换个关键词试试",
        ) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(items = state.items, key = { it.id }) { user ->
                    SearchUserRow(
                        user = user,
                        followed = user.id in followedIds,
                        showFollow = user.id != selfId,
                        onRowClick = { onUserClick(user.id) },
                        onFollowToggle = { onFollowToggle(user) },
                    )
                }
                item { XhsListFooter(state = state, noMoreText = "无更多用户") }
            }
        }
    }
}
