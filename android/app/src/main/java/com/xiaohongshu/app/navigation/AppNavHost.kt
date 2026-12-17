package com.xiaohongshu.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.DisposableEffectResult
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.xiaohongshu.app.data.dto.NotificationCategory
import com.xiaohongshu.app.di.AppContainer
import com.xiaohongshu.app.feature.auth.AuthRoute
import com.xiaohongshu.app.feature.detail.NoteDetailRoute
import com.xiaohongshu.app.feature.message.ChatRoute
import com.xiaohongshu.app.feature.message.NotificationListRoute
import com.xiaohongshu.app.feature.profile.EditProfileRoute
import com.xiaohongshu.app.feature.profile.UserProfileRoute
import com.xiaohongshu.app.feature.publish.PublishFormRoute
import com.xiaohongshu.app.feature.search.SearchResultRoute
import com.xiaohongshu.app.feature.search.SearchRoute
import com.xiaohongshu.app.navigation.Transitions.popEnter
import com.xiaohongshu.app.navigation.Transitions.popExit
import com.xiaohongshu.app.navigation.Transitions.pushEnter
import com.xiaohongshu.app.navigation.Transitions.pushExit

@Composable
fun AppNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val navigator = remember(navController) { NavControllerNavigator(navController, container) }
    val session by container.sessionManager.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(container) {
        container.sessionExpiryNotifier.events.collect {
            container.sessionManager.onSessionExpired()
            container.interactionStore.clear()
            container.unreadCountCenter.clear()
            container.realtimeConnection.disconnect()

            val current = navController.currentDestination?.route
            if (current != Routes.AUTH) {
                navigator.toLogin()
            }
        }
    }

    LaunchedEffect(container) {
        container.sessionManager.restore()
        container.unreadCountCenter.refresh()
    }

    DisposableEffect(lifecycleOwner, session.loggedIn, container) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START ->
                    if (session.loggedIn) {
                        container.unreadCountCenter.start(scope)
                        container.realtimeConnection.connect()
                    }
                Lifecycle.Event.ON_STOP -> {
                    container.unreadCountCenter.stop()
                    container.realtimeConnection.disconnect()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (session.loggedIn) {
            container.unreadCountCenter.start(scope)
            container.realtimeConnection.connect()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            container.unreadCountCenter.stop()
            container.realtimeConnection.disconnect()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.MAIN,

        enterTransition = { pushEnter() },
        exitTransition = { pushExit() },
        popEnterTransition = { popEnter() },
        popExitTransition = { popExit() },
    ) {

        composable(
            route = Routes.MAIN,
            enterTransition = { EnterTransition.None },
        ) { MainScaffold(navigator) }

        composable(Routes.AUTH) { AuthRoute(navigator) }

        composable(Routes.SEARCH) { SearchRoute(navigator) }
        composable(
            route = Routes.SEARCH_RESULT_PATTERN,
            arguments = listOf(
                navArgument(Routes.ARG_KEYWORD) {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            SearchResultRoute(
                navigator = navigator,
                keyword = entry.arguments?.getString(Routes.ARG_KEYWORD).orEmpty(),
            )
        }

        composable(
            route = Routes.NOTE_DETAIL_PATTERN,
            arguments = listOf(navArgument(Routes.ARG_POST_ID) { type = NavType.LongType }),
        ) { entry ->
            NoteDetailRoute(
                navigator = navigator,
                postId = entry.arguments?.getLong(Routes.ARG_POST_ID) ?: 0L,
            )
        }

        composable(Routes.PUBLISH_FORM) { PublishFormRoute(navigator) }

        composable(
            route = Routes.USER_PROFILE_PATTERN,
            arguments = listOf(navArgument(Routes.ARG_USER_ID) { type = NavType.LongType }),
        ) { entry ->
            UserProfileRoute(
                navigator = navigator,
                userId = entry.arguments?.getLong(Routes.ARG_USER_ID) ?: 0L,
            )
        }

        composable(Routes.EDIT_PROFILE) { EditProfileRoute(navigator) }

        composable(
            route = Routes.NOTIFICATIONS_PATTERN,
            arguments = listOf(navArgument(Routes.ARG_CATEGORY) { type = NavType.IntType }),
        ) { entry ->
            NotificationListRoute(
                navigator = navigator,
                category = NotificationCategory.entries
                    .firstOrNull { it.value == entry.arguments?.getInt(Routes.ARG_CATEGORY) }
                    ?: NotificationCategory.LIKE_COLLECT,
            )
        }

        composable(
            route = Routes.CHAT_PATTERN,
            arguments = listOf(
                navArgument(Routes.ARG_CONVERSATION_ID) { type = NavType.LongType },
                navArgument(Routes.ARG_PEER_ID) { type = NavType.LongType },
                navArgument(Routes.ARG_PEER_NICKNAME) {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument(Routes.ARG_PEER_AVATAR) {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            ChatRoute(
                navigator = navigator,
                conversationId = entry.arguments?.getLong(Routes.ARG_CONVERSATION_ID) ?: 0L,
                peerId = entry.arguments?.getLong(Routes.ARG_PEER_ID) ?: 0L,
                peerNickname = entry.arguments?.getString(Routes.ARG_PEER_NICKNAME).orEmpty(),
                peerAvatar = entry.arguments?.getString(Routes.ARG_PEER_AVATAR).orEmpty(),
            )
        }
    }
}

private class NavControllerNavigator(
    private val navController: NavController,
    private val container: AppContainer,
) : AppNavigator {

    override fun back() {
        navController.popBackStack()
    }

    private fun navigateChecked(route: String) {
        val current = navController.currentBackStackEntry ?: return
        if (current.lifecycle.currentState != Lifecycle.State.RESUMED) return
        navController.navigate(route) { launchSingleTop = true }
    }

    override fun toMain() {
        navController.popBackStack(Routes.MAIN, inclusive = false)
    }

    override fun toLogin() {

        navController.navigate(Routes.AUTH) { launchSingleTop = true }
    }

    override fun popLogin() {
        container.loginGate.consumePending()
        navController.popBackStack()
    }

    override fun toSearch() {
        navigateChecked(Routes.SEARCH)
    }

    override fun toSearchResult(keyword: String) {
        navigateChecked(Routes.searchResult(keyword))
    }

    override fun toNoteDetail(postId: Long) {
        navigateChecked(Routes.noteDetail(postId))
    }

    override fun toUserProfile(userId: Long) {
        navigateChecked(Routes.userProfile(userId))
    }

    override fun toEditProfile() {
        navigateChecked(Routes.EDIT_PROFILE)
    }

    override fun toNotifications(category: NotificationCategory) {
        navigateChecked(Routes.notifications(category.value))
    }

    override fun toChat(conversationId: Long, peerId: Long, peerNickname: String, peerAvatar: String) {
        navigateChecked(Routes.chat(conversationId, peerId, peerNickname, peerAvatar))
    }

    override fun toPublishForm() {
        navigateChecked(Routes.PUBLISH_FORM)
    }

}
