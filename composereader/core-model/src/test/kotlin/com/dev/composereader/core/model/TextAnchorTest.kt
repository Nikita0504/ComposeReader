package com.dev.composereader.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

public class TextAnchorTest {

    @Test
    public fun `anchor stores model coordinates quote and optional context`() {
        val anchor = TextAnchor(
            sectionIndex = 2,
            blockIndex = 3,
            start = 4,
            end = 9,
            selectedText = "hello",
            contextBefore = "say ",
            contextAfter = " world",
        )

        assertEquals(2, anchor.sectionIndex)
        assertEquals(3, anchor.blockIndex)
        assertEquals(4, anchor.start)
        assertEquals(9, anchor.end)
        assertEquals("hello", anchor.selectedText)
        assertEquals("say ", anchor.contextBefore)
        assertEquals(" world", anchor.contextAfter)
    }

    @Test
    public fun `context defaults to null`() {
        val anchor = TextAnchor(
            sectionIndex = 0,
            blockIndex = 0,
            start = 0,
            end = 1,
            selectedText = "a",
        )

        assertNull(anchor.contextBefore)
        assertNull(anchor.contextAfter)
    }

    @Test(expected = IllegalArgumentException::class)
    public fun `negative section index is rejected`() {
        TextAnchor(sectionIndex = -1, blockIndex = 0, start = 0, end = 1, selectedText = "a")
    }

    @Test(expected = IllegalArgumentException::class)
    public fun `negative block index is rejected`() {
        TextAnchor(sectionIndex = 0, blockIndex = -1, start = 0, end = 1, selectedText = "a")
    }

    @Test(expected = IllegalArgumentException::class)
    public fun `negative start is rejected`() {
        TextAnchor(sectionIndex = 0, blockIndex = 0, start = -1, end = 1, selectedText = "a")
    }

    @Test(expected = IllegalArgumentException::class)
    public fun `empty range is rejected`() {
        TextAnchor(sectionIndex = 0, blockIndex = 0, start = 2, end = 2, selectedText = "a")
    }

    @Test(expected = IllegalArgumentException::class)
    public fun `reversed range is rejected`() {
        TextAnchor(sectionIndex = 0, blockIndex = 0, start = 3, end = 2, selectedText = "a")
    }

    @Test(expected = IllegalArgumentException::class)
    public fun `empty selected text is rejected`() {
        TextAnchor(sectionIndex = 0, blockIndex = 0, start = 0, end = 1, selectedText = "")
    }
}
