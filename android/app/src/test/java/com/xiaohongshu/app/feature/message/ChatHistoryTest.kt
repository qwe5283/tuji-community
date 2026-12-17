package com.xiaohongshu.app.feature.message

import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.domain.model.ImMessage
import com.xiaohongshu.app.domain.model.Paged
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatHistoryTest {
    private fun msg(id: Long) = ImMessage(id, 1, 2, "text", 0)

    @Test
    fun reconnectCrossesThreePagesAndKeepsLiveFrames() = runBlocking {
        val result = catchUp(10L) { page ->
            val end = 55L - (page - 1) * 20
            ApiResult.Ok(Paged((maxOf(1L, end - 19)..end).map(::msg), page, 55, 3))
        }
        val current = listOf(msg(10), msg(55), msg(56))
        val merged = mergeMessages(current, (result as ApiResult.Ok).data.items)
        assertEquals((1L..56L).toList(), merged.map { it.id })
    }

    @Test
    fun acknowledgementMatchesSenderAndClientIdOnly() {
        val pending = msg(-1).copy(clientId = "a", state = ImMessage.SendState.Failed)
        val other = msg(2).copy(senderId = 3, clientId = "a")
        val saved = msg(3).copy(clientId = "a")
        val sending = pending.copy(id = -2, clientId = "b", state = ImMessage.SendState.Sending)
        val before = mergeMessages(listOf(pending, sending), listOf(other))
        assertEquals(listOf(other, pending, sending), before)
        assertEquals(listOf(other, saved, sending), mergeMessages(before, listOf(saved, other)))
    }

    @Test
    fun failedSecondPageCannotAdvanceHistory() = runBlocking {
        val result = catchUp(1L) { page ->
            if (page == 1) ApiResult.Ok(Paged(listOf(msg(25)), 1, 25, 2))
            else ApiResult.Unauthorized
        }
        assertEquals(ApiResult.Unauthorized, result)
    }
}
