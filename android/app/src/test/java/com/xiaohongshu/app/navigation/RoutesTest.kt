package com.xiaohongshu.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutesTest {
    @Test
    fun spacesAreDistinctFromLiteralPlusSignsAndQuerySeparators() {
        assertEquals("search/result?keyword=Morning%20light%2B1%26more%23",
            Routes.searchResult("Morning light+1&more#"))
        assertEquals("chat/1/2?peerNickname=A%20B&peerAvatar=a%2Bb",
            Routes.chat(1L, 2L, "A B", "a+b"))
    }
}
