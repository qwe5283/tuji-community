package com.xiaohongshu.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.ui.PostWaterfall
import com.xiaohongshu.app.core.ui.XhsListFooter
import com.xiaohongshu.app.core.ui.XhsListStateHost
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.di.appViewModel
import com.xiaohongshu.app.domain.model.Note
import com.xiaohongshu.app.navigation.AppNavigator

@Composable
fun HomeRoute(navigator: AppNavigator) {
    val container = LocalAppContainer.current
    val vm: HomeViewModel = appViewModel {
        HomeViewModel(
            posts = it.postRepository,
            interactions = it.interactionStore,
            session = it.sessionManager,
            toasts = it.toastController,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val session by container.sessionManager.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.tab, session.loggedIn) { vm.ensureLoaded() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.onResumed()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    HomeScreen(
        state = state,
        discoverGrid = vm.discoverGrid,
        followingGrid = vm.followingGrid,
        loggedIn = session.loggedIn,
        onTabSelect = { tab ->
            if (tab == HomeTab.DISCOVER) vm.selectTab(tab)
            else if (!container.loginGate.runOrDefer { vm.selectTab(tab) }) navigator.toLogin()
        },

        onSearchClick = navigator::toSearch,
        onNoteClick = navigator::toNoteDetail,
        onAuthorClick = navigator::toUserProfile,

        onLikeClick = { note ->
            if (!container.loginGate.runOrDefer { vm.toggleLike(note) }) navigator.toLogin()
        },
        onRetry = vm::retry,
        onLoadMore = vm::loadMore,
        onLogin = navigator::toLogin,
    )
}

@Composable
private fun HomeScreen(
    state: HomeUiState,
    discoverGrid: LazyStaggeredGridState,
    followingGrid: LazyStaggeredGridState,
    loggedIn: Boolean,
    onTabSelect: (HomeTab) -> Unit,
    onSearchClick: () -> Unit,
    onNoteClick: (Long) -> Unit,
    onAuthorClick: (Long) -> Unit,
    onLikeClick: (Note) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onLogin: () -> Unit,
) {

    val grid: LazyStaggeredGridState = when (state.tab) {
        HomeTab.DISCOVER -> discoverGrid
        HomeTab.FOLLOWING -> followingGrid
    }

    StaggeredLoadMoreEffect(
        gridState = grid,
        enabled = state.page.hasContent && !state.page.endReached,
        onLoadMore = onLoadMore,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(XhsColor.Bg),
    ) {
        HomeTopBar(
            tab = state.tab,
            onTabSelect = onTabSelect,
            onSearchClick = onSearchClick,
        )

        Box(modifier = Modifier.weight(1f).background(XhsColor.WaterfallBg)) {
            XhsListStateHost(
                state = state.page,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize(),

                emptyText = if (state.tab == HomeTab.FOLLOWING) {
                    if (loggedIn) "关注的人还没有发布笔记" else "登录后查看关注动态"
                } else {
                    "还没有笔记，快来发布第一条吧～"
                },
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

                        bottom = if (loggedIn) Dimens.waterfallMargin
                        else Dimens.waterfallMargin + HomeGuestBarReserved,
                    ),

                    header = when {
                        state.tab == HomeTab.FOLLOWING && loggedIn && state.followingAuthors.isNotEmpty() -> {
                            {
                                FollowingAuthorBar(
                                    followingAuthors = state.followingAuthors,
                                    onAuthorClick = onAuthorClick,
                                    modifier = Modifier.bleedHorizontally(Dimens.waterfallMargin),
                                )
                            }
                        }
                        else -> null
                    },
                    footer = { XhsListFooter(state = state.page) },
                )
            }

            if (!loggedIn) {
                GuestLoginBar(
                    onLogin = onLogin,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = Dimens.s8, vertical = Dimens.s8),
                )
            }
        }
    }
}

@Composable
private fun StaggeredLoadMoreEffect(
    gridState: LazyStaggeredGridState,
    enabled: Boolean,
    onLoadMore: () -> Unit,
) {
    val nearBottom by remember(gridState) {
        derivedStateOf {
            val layout = gridState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index
                ?: return@derivedStateOf false
            lastVisible >= layout.totalItemsCount - 1 - PRELOAD_ITEM_COUNT
        }
    }

    LaunchedEffect(nearBottom, enabled) {
        if (enabled && nearBottom) onLoadMore()
    }
}

private const val PRELOAD_ITEM_COUNT = 6

private fun Modifier.bleedHorizontally(inset: Dp): Modifier = layout { measurable, constraints ->
    val insetPx = inset.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(maxWidth = constraints.maxWidth + insetPx * 2),
    )
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-insetPx, 0) }
}
