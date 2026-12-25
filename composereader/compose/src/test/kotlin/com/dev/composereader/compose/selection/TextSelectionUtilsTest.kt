package com.dev.composereader.compose.selection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

public class TextSelectionUtilsTest {

    @Test
    public fun `anchor takes quote and clips context to same block limit`() {
        val text: String = "a".repeat(40) + "SELECTED" + "b".repeat(40)
        val start: Int = 40
        val end: Int = start + "SELECTED".length

        val anchor = createTextAnchor(
            sectionIndex = 2,
            blockIndex = 3,
            blockText = text,
            start = start,
            end = end,
        )

        assertNotNull(anchor)
        assertEquals(2, anchor?.sectionIndex)
        assertEquals(3, anchor?.blockIndex)
        assertEquals(start, anchor?.start)
        assertEquals(end, anchor?.end)
        assertEquals("SELECTED", anchor?.selectedText)
        assertEquals("a".repeat(ANCHOR_CONTEXT_LIMIT), anchor?.contextBefore)
        assertEquals("b".repeat(ANCHOR_CONTEXT_LIMIT), anchor?.contextAfter)
    }

    @Test
    public fun `anchor context is null at block boundaries`() {
        val anchor = createTextAnchor(
            sectionIndex = 0,
            blockIndex = 0,
            blockText = "word",
            start = 0,
            end = 4,
        )

        assertEquals("word", anchor?.selectedText)
        assertNull(anchor?.contextBefore)
        assertNull(anchor?.contextAfter)
    }

    @Test
    public fun `anchor clamps range and returns null for empty result`() {
        val clamped = createTextAnchor(
            sectionIndex = 0,
            blockIndex = 0,
            blockText = "abc",
            start = 1,
            end = 99,
        )
        assertEquals(1, clamped?.start)
        assertEquals(3, clamped?.end)
        assertEquals("bc", clamped?.selectedText)

        assertNull(createTextAnchor(0, 0, "abc", start = 3, end = 3))
        assertNull(createTextAnchor(0, 0, "", start = 0, end = 1))
    }

    @Test
    public fun `word range covers letters and digits`() {
        val text = "Привет, мир 42!"
        assertEquals(0..5, wordRangeAt(text, offset = 2))
        assertEquals(8..10, wordRangeAt(text, offset = 9))
        assertEquals(12..13, wordRangeAt(text, offset = 13))
        assertEquals(6..6, wordRangeAt(text, offset = 6))
        assertEquals(14..14, wordRangeAt(text, offset = 99))
        assertNull(wordRangeAt("", offset = 0))
    }
}
