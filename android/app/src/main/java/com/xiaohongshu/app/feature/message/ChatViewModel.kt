package com.xiaohongshu.app.feature.message

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaohongshu.app.core.realtime.RealtimeConnection
import com.xiaohongshu.app.core.realtime.RealtimeEvent
import com.xiaohongshu.app.data.local.SessionManager
import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.userMessage
import com.xiaohongshu.app.data.repo.ChatRepository
import com.xiaohongshu.app.domain.model.ImMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import com.xiaohongshu.app.domain.model.Paged
import kotlinx.coroutines.Job
import java.util.UUID

/** 私聊页 UI 状态。 */
internal data class ChatUiState(
    val conversationId: Long = 0,
    val peerId: Long = 0,
    val peerNickname: String = "",
    val peerAvatar: String = "",
    /** 按时间正序（最旧在前）；含本地临时消息（id < 0）。 */
    val messages: List<ImMessage> = emptyList(),
    val loading: Boolean = false,
    /** 首次加载失败文案（可展示重试）；null = 正常。 */
    val error: String? = null,
    val input: String = "",
    /** 向上翻页加载更早消息中。 */
    val loadingEarlier: Boolean = false,
    /** 更早的历史已到底。 */
    val noMoreEarlier: Boolean = false,
)

/**
 * 私聊页。
 *
 * 数据来源：
 * - 历史：`GET /api/chat/{id}/messages`（分页按 id 升序，page 越小越新；
 *   故 [loadEarlier] 递增 page 并向**头部**拼接）；
 * - 发送：`POST .../messages` 带 [clientId][ImMessage.clientId]（服务端幂等去重，
 *   失败重试带同一个 clientId）；
 * - 已读：`PUT .../read`（进入会话 + 收到对方新消息时静默上报）；
 * - 实时：订阅 [RealtimeConnection] 的 `chat.msg`——本会话的消息直接上屏，
 *   **自己发的**（多设备回显）按 id 去重跳过。
 *
 * 乐观发送：本地临时消息 id 用 [LocalIdSeed] 取负数，绝不与服务端 id 冲突；
 * 成功后按 clientId 匹配替换，失败置 [ImMessage.SendState.Failed]（点气泡重发）。
 */
internal class ChatViewModel(
    private val conversationId: Long,
    peerId: Long,
    peerNickname: String,
    peerAvatar: String,
    private val repository: ChatRepository,
    private val realtime: RealtimeConnection,
    private val session: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(
        ChatUiState(
            conversationId = conversationId,
            peerId = peerId,
            peerNickname = peerNickname,
            peerAvatar = peerAvatar,
            loading = true,
        ),
    )
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    /** 已加载到的最老一页（page 越小越新；0 = 尚未加载）。 */
    private var oldestPage = 0
    private var historyJob: Job? = null
    // 只推进到完整补拉的水位，避免刚重连的实时帧掩盖缺口。
    private var syncedId: Long? = null
    private var historyReady = false

    init {
        // 实时推送：只接本会话的消息；ReadReceipt 本版不渲染
        realtime.events
            .onEach { event ->
                if (event is RealtimeEvent.Connected && event.connected) loadInitial()
                if (event is RealtimeEvent.NewMessage &&
                    event.message.conversationId == conversationId
                ) {
                    onRemoteMessage(event.message)
                }
            }
            .launchIn(viewModelScope)

        loadInitial()
    }

    /** 进入会话：拉最近 20 条 + 静默已读上报。 */
    private fun loadInitial() {
        historyJob?.cancel()
        historyReady = false
        historyJob = viewModelScope.launch {
            _state.value = _state.value.copy(loading = syncedId == null, loadingEarlier = false, error = null)
            val result = catchUp(syncedId) { page -> repository.messages(conversationId, page, PAGE_SIZE) }
            when (result) {
                is ApiResult.Ok -> {
                    val history = result.data
                    oldestPage = maxOf(oldestPage, history.page)
                    syncedId = maxOf(syncedId ?: 0L, history.items.maxOfOrNull { it.id } ?: 0L)
                    _state.value = _state.value.copy(
                        messages = mergeMessages(_state.value.messages, history.items),
                        loading = false,
                        error = null,
                        noMoreEarlier = _state.value.noMoreEarlier || !history.hasMore,
                    )
                    historyReady = true
                    markRead()
                }
                else -> {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = result.userMessage(),
                    )
                }
            }
        }
    }

    fun retry() = loadInitial()

    /** 向上翻页：拉更早一页，拼到头部。 */
    fun loadEarlier() {
        val current = _state.value
        if (historyJob?.isActive == true || current.loadingEarlier || current.noMoreEarlier || current.loading) return
        val nextPage = oldestPage + 1
        historyJob = viewModelScope.launch {
            _state.value = current.copy(loadingEarlier = true)
            when (val result = repository.messages(conversationId, page = nextPage, pageSize = PAGE_SIZE)) {
                is ApiResult.Ok -> {
                    if (result.data.items.isEmpty()) {
                        _state.value = _state.value.copy(
                            loadingEarlier = false,
                            noMoreEarlier = true,
                        )
                        return@launch
                    }
                    oldestPage = result.data.page
                    _state.value = _state.value.copy(
                        messages = mergeMessages(_state.value.messages, result.data.items),
                        loadingEarlier = false,
                        noMoreEarlier = !result.data.hasMore,
                    )
                }
                else -> _state.value = _state.value.copy(loadingEarlier = false)
            }
        }
    }

    // ------------------------------------------------------------------ 输入与发送

    fun onInputChange(text: String) {
        _state.value = _state.value.copy(input = text)
    }

    /** 发送（乐观）。空白与超长在本地拦下，不请求。 */
    fun send() {
        val content = _state.value.input.trim()
        if (content.isEmpty() || content.length > MAX_CONTENT_LEN) return
        val clientId = UUID.randomUUID().toString()
        _state.value = _state.value.copy(input = "")
        val optimistic = ImMessage(
            id = ImMessage.LocalIdSeed--,
            conversationId = conversationId,
            senderId = session.currentUserId,
            content = content,
            time = System.currentTimeMillis(),
            clientId = clientId,
            state = ImMessage.SendState.Sending,
        )
        _state.value = _state.value.copy(messages = _state.value.messages + optimistic)
        dispatch(optimistic)
    }

    /** 失败气泡点按重试：同一 clientId 重发（服务端幂等）。 */
    fun retry(message: ImMessage) {
        if (message.state != ImMessage.SendState.Failed) return
        val pending = message.copy(state = ImMessage.SendState.Sending)
        replace(pending)
        dispatch(pending)
    }

    private fun dispatch(message: ImMessage) {
        viewModelScope.launch {
            when (val result = repository.sendMessage(
                conversationId = conversationId,
                content = message.content,
                clientId = message.clientId,
            )) {
                is ApiResult.Ok -> {
                    _state.value = _state.value.copy(
                        messages = mergeMessages(_state.value.messages.filterNot { it.id == message.id }, listOf(result.data)),
                    )
                }
                else -> replace(message.copy(state = ImMessage.SendState.Failed))
            }
        }
    }

    private fun replace(message: ImMessage) {
        _state.value = _state.value.copy(
            messages = _state.value.messages.map { if (it.id == message.id) message else it },
        )
    }

    // ------------------------------------------------------------------ 实时消息

    /**
     * WS 推送的新消息：id 已存在则跳过（去重自己消息的多设备回显 / 历史里已有的）；
     * 否则追加 + 静默已读（会话在前台 = 已读）。
     */
    private fun onRemoteMessage(message: ImMessage) {
        if (_state.value.messages.any { it.id == message.id }) return
        _state.value = _state.value.copy(messages = mergeMessages(_state.value.messages, listOf(message)))
        // 只有对方发来的才需要上报已读；自己多设备的回显不影响未读数
        if (message.senderId != session.currentUserId && historyReady) markRead()
    }

    private fun markRead() {
        repository.markRead(conversationId)
    }

    private companion object {
        const val PAGE_SIZE = 20
        const val MAX_CONTENT_LEN = 500
    }
}

internal suspend fun catchUp(
    syncedId: Long?,
    fetch: suspend (Int) -> ApiResult<Paged<ImMessage>>,
): ApiResult<Paged<ImMessage>> {
    val items = mutableListOf<ImMessage>()
    var page = 1
    while (true) {
        val result = fetch(page++)
        if (result !is ApiResult.Ok) return result
        val batch = result.data
        items += batch.items
        if (syncedId == null || !batch.hasMore || batch.items.isEmpty() || batch.items.any { it.id <= syncedId }) {
            return ApiResult.Ok(batch.copy(items = items))
        }
    }
}

internal fun mergeMessages(current: List<ImMessage>, incoming: List<ImMessage>): List<ImMessage> {
    val all = incoming + current
    val saved = all.filter { it.id > 0 }.distinctBy { it.id }.sortedBy { it.id }
    val acknowledged = saved.filter { it.clientId.isNotBlank() }.map { it.senderId to it.clientId }.toSet()
    return saved + current.filter { it.id < 0 && (it.senderId to it.clientId) !in acknowledged }
}
