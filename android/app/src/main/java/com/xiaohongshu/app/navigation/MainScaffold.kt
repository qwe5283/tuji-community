package com.xiaohongshu.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaohongshu.app.core.ui.XhsBottomTabBar
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.feature.home.HomeRoute
import com.xiaohongshu.app.feature.message.MarkAllReadSheet
import com.xiaohongshu.app.feature.message.MessageRoute
import com.xiaohongshu.app.feature.profile.MyProfileRoute
import com.xiaohongshu.app.feature.profile.ProfileDrawer
import com.xiaohongshu.app.feature.profile.ProfileLogoutSheet
import com.xiaohongshu.app.feature.publish.PublishEntrySheet

object Tabs {
    const val HOME = 0
    const val PUBLISH = 2
    const val MESSAGE = 3
    const val ME = 4
}

@Composable
fun MainScaffold(navigator: AppNavigator) {
    val container = LocalAppContainer.current
    val session by container.sessionManager.state.collectAsStateWithLifecycle()
    val unread by container.unreadCountCenter.counts.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(Tabs.HOME) }
    var showPublishSheet by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var logoutVisible by remember { mutableStateOf(false) }
    var markAllReadVisible by remember { mutableStateOf(false) }

    LaunchedEffect(session.loggedIn) {
        if (!session.loggedIn) {
            selectedTab = Tabs.HOME
            showPublishSheet = false
            drawerOpen = false
            logoutVisible = false
            markAllReadVisible = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                Tabs.HOME -> HomeRoute(navigator)
                Tabs.MESSAGE -> MessageRoute(
                    navigator = navigator,
                    onMarkAllReadRequest = { markAllReadVisible = true },
                )
                else -> MyProfileRoute(
                    navigator = navigator,
                    onOpenDrawer = { drawerOpen = true },
                )
            }
        }

        XhsBottomTabBar(
            selectedIndex = selectedTab,
            unreadCount = unread.total,
            onSelect = { index ->
                when (index) {

                    Tabs.MESSAGE, Tabs.ME ->
                        if (session.loggedIn) selectedTab = index else navigator.toLogin()

                    else -> selectedTab = index
                }
            },
            onPublish = {
                if (session.loggedIn) showPublishSheet = true else navigator.toLogin()
            },
        )
    }

    PublishEntrySheet(
        visible = showPublishSheet,
        onDismiss = { showPublishSheet = false },
        navigator = navigator,
    )

    MarkAllReadSheet(
        visible = markAllReadVisible,
        onDismiss = { markAllReadVisible = false },
    )

    ProfileDrawer(
        visible = drawerOpen,
        user = session.user,
        onDismiss = { drawerOpen = false },
        onLogout = {
            drawerOpen = false
            logoutVisible = true
        },
    )

    ProfileLogoutSheet(
        visible = logoutVisible,
        onDismiss = { logoutVisible = false },
        onLoggedOut = {
            logoutVisible = false
            navigator.toMain()
        },
    )
}
