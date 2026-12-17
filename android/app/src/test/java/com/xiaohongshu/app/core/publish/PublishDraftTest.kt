package com.xiaohongshu.app.core.publish

import org.junit.Assert.*
import org.junit.Test

class PublishDraftTest {
    private val image = DraftMedia("photo.jpg", "image/jpeg")

    @Test fun acceptsAtMostNineAndKeepsLastImage() {
        val draft = PublishDraft()
        assertTrue(draft.addMedia(List(9) { image }))
        assertFalse(draft.addMedia(listOf(image)))
        repeat(9) { draft.removeAt(0) }
        assertEquals(1, draft.imageCount)
        draft.reset()
        assertFalse(draft.hasMedia)
    }

    @Test fun rejectsNonImagesAndPreservesUploadOrder() {
        val draft = PublishDraft()
        assertFalse(draft.addMedia(listOf(DraftMedia("a.bin", "application/octet-stream"))))
        draft.addMedia(listOf(image, image))
        draft.updateMedia(1) { it.copy(remoteUrl = "second") }
        assertTrue(draft.hasPendingUpload)
        draft.updateMedia(0) { it.copy(remoteUrl = "first") }
        assertFalse(draft.hasPendingUpload)
        assertEquals(listOf("first", "second"), draft.remoteImageUrls())
    }
}
