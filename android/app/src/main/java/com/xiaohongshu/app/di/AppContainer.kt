package com.xiaohongshu.app.di

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.xiaohongshu.app.BuildConfig
import com.xiaohongshu.app.core.auth.LoginGate
import com.xiaohongshu.app.core.image.ImageLoader
import com.xiaohongshu.app.core.interact.InteractionStore
import com.xiaohongshu.app.core.net.ApiClient
import com.xiaohongshu.app.core.net.SessionExpiryNotifier
import com.xiaohongshu.app.core.net.TokenHolder
import com.xiaohongshu.app.core.notify.UnreadCountCenter
import com.xiaohongshu.app.core.publish.PublishDraft
import com.xiaohongshu.app.core.realtime.RealtimeConnection
import com.xiaohongshu.app.core.ui.ToastController
import com.xiaohongshu.app.data.local.SearchHistoryStore
import com.xiaohongshu.app.data.local.DataStoreSessionLocalStore
import com.xiaohongshu.app.data.local.SessionManager
import com.xiaohongshu.app.data.repo.ChatRepository
import com.xiaohongshu.app.data.repo.CommentRepository
import com.xiaohongshu.app.data.repo.FollowRepository
import com.xiaohongshu.app.data.repo.NotificationRepository
import com.xiaohongshu.app.data.repo.PostRepository
import com.xiaohongshu.app.data.repo.UploadRepository
import com.xiaohongshu.app.data.repo.UserRepository
import okhttp3.OkHttpClient

class AppContainer(application: Application) {

    val toastController = ToastController()

    private val tokenHolder = TokenHolder()

    val sessionExpiryNotifier = SessionExpiryNotifier()

    private val apis = ApiClient.create(
        baseUrl = BuildConfig.XHS_BASE_URL,
        tokenProvider = tokenHolder,
        sessionExpiryNotifier = sessionExpiryNotifier,
        debugLogging = BuildConfig.DEBUG,
    )

    val sessionManager = SessionManager(DataStoreSessionLocalStore(application), apis.user, tokenHolder)

    val interactionStore = InteractionStore(
        likeApi = apis.like,
        collectApi = apis.collect,
        followApi = apis.follow,
        toasts = toastController,
    )

    val imageLoader = ImageLoader(application)

    val searchHistoryStore = SearchHistoryStore(application)

    val loginGate = LoginGate(sessionManager)

    val publishDraft = PublishDraft()

    val postRepository = PostRepository(apis.post, apis.like, apis.collect)
    val userRepository = UserRepository(apis.user)
    val commentRepository = CommentRepository(apis.comment)
    val followRepository = FollowRepository(apis.follow)
    val notificationRepository = NotificationRepository(apis.notification)
    val chatRepository = ChatRepository(apis.chat, tokenHolder)
    val uploadRepository = UploadRepository(apis.upload)

    val realtimeConnection = RealtimeConnection(
        connectivity = application.getSystemService(android.net.ConnectivityManager::class.java),
        evictIdleConnections = apis.evictIdleConnections,
        baseUrl = BuildConfig.XHS_BASE_URL,
        tokenProvider = tokenHolder,
        client = OkHttpClient.Builder().build(), // WS 不复用 Retrofit 的 15s 超时装配
    )

    val unreadCountCenter = UnreadCountCenter(notificationRepository, sessionManager, realtimeConnection)
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("LocalAppContainer 未提供：请在 XhsTheme 外层用 CompositionLocalProvider 注入")
}

@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    noinline create: (AppContainer) -> VM,
): VM {
    val container = LocalAppContainer.current
    return viewModel(
        modelClass = VM::class.java,
        key = key,
        factory = viewModelFactory { initializer { create(container) } },
    )
}
