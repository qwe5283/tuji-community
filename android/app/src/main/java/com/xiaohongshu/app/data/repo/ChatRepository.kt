package com.xiaohongshu.app.data.repo

import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.TokenProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.xiaohongshu.app.core.net.apiCall
import com.xiaohongshu.app.core.net.map
import com.xiaohongshu.app.core.net.unwrap
import com.xiaohongshu.app.data.api.ChatApi
import com.xiaohongshu.app.data.dto.CreateConversationRequest
import com.xiaohongshu.app.data.dto.SendMessageRequest
import com.xiaohongshu.app.data.mapper.toConversationPage
import com.xiaohongshu.app.data.mapper.toDomain
import com.xiaohongshu.app.data.mapper.toMessagePage
import com.xiaohongshu.app.domain.model.Conversation
import com.xiaohongshu.app.domain.model.ImMessage
import com.xiaohongshu.app.domain.model.Paged
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * IM 私信数据源。
 *
 * 边界：本类只做「取数 + 映射」。实时推送（新消息/已读回执）由
 * [com.xiaohongshu.app.core.realtime.RealtimeConnection] 负责，页面层把两者接起来。
 */
class ChatRepository(private val chatApi: ChatApi, private val session: TokenProvider) {

    private val readScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // 会话列表等已读请求完成后再加载，避免旧的未读数覆盖刚更新的状态。
    private val readYourWrites = Mutex()
    private val _read = MutableSharedFlow<Long>(extraBufferCapacity = 16)
    val read = _read.asSharedFlow()

    /** 会话列表（按 lastMessageTime 倒序；服务端只返回有消息的会话）。 */
    suspend fun conversations(page: Int, pageSize: Int): ApiResult<Paged<Conversation>> = readYourWrites.withLock {
        apiCall {
            chatApi.conversations(pageNum = page, pageSize = pageSize).unwrap()
        }.map { it.toConversationPage() }
    }

    /**
     * 历史消息。返回的 [Paged] 每页内部按时间正序展示，
     * [Paged.page] 越小越新——向上翻页请递增 page。
     */
    suspend fun messages(
        conversationId: Long,
        page: Int,
        pageSize: Int,
    ): ApiResult<Paged<ImMessage>> = apiCall {
        chatApi.messages(conversationId = conversationId, pageNum = page, pageSize = pageSize).unwrap()
    }.map { it.toMessagePage() }

    /**
     * 创建/获取会话（同一对用户幂等）。「私信」按钮点击时调用。
     * 对方是当前用户自己 → `8002`；对方不存在 → `1001`。
     */
    suspend fun ensureConversation(peerId: Long): ApiResult<Conversation> = apiCall {
        chatApi.createConversation(CreateConversationRequest(peerId = peerId)).unwrap()
    }.map { it.toDomain() }

    /**
     * 发送消息。[clientId] 由调用方生成并**在重试时保持不变**——
     * 服务端按（会话，发送者，clientId）幂等去重，重发返回同一条已落库消息。
     */
    suspend fun sendMessage(
        conversationId: Long,
        content: String,
        clientId: String,
    ): ApiResult<ImMessage> = apiCall {
        chatApi.sendMessage(
            conversationId = conversationId,
            body = SendMessageRequest(content = content, clientId = clientId),
        ).unwrap()
    }.map { it.toDomain() }

    // 已经看到的消息即使在返回列表时也要完成上报。换账号后丢弃旧任务与响应。
    fun markRead(conversationId: Long) {
        val token = session.token() ?: return
        readScope.launch {
            readYourWrites.withLock {
                if (session.token() != token) return@withLock
                val result = apiCall { chatApi.markRead(conversationId).unwrap() }
                if (result is ApiResult.Ok && session.token() == token) _read.tryEmit(conversationId)
            }
        }
    }
}
