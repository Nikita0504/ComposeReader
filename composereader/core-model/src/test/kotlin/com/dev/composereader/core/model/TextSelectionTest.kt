package com.dev.composereader.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

public class TextSelectionTest {

    @Test
    public fun singleBlockSelectionTextMatchesAnchor() {
        val anchor = TextAnchor(
            sectionIndex = 0,
            blockIndex = 1,
            start = 2,
            end = 7,
            selectedText = "hello",
        )
        val selection = TextSelection(listOf(anchor))

        assertEquals(listOf(anchor), selection.anchors)
        assertEquals("hello", selection.selectedText)
    }

    @Test
    public fun multiBlockSelectionJoinsQuotesWithNewline() {
        val selection = TextSelection(
            listOf(
                TextAnchor(0, 0, 0, 3, "one"),
                TextAnchor(0, 2, 1, 4, "two"),
                TextAnchor(1, 1, 0, 5, "three"),
            ),
        )

        assertEquals("one\ntwo\nthree", selection.selectedText)
    }

    @Test(expected = IllegalArgumentException::class)
    public fun emptyAnchorsAreRejected() {
        TextSelection(emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    public fun duplicateBlockAnchorsAreRejected() {
        TextSelection(
            listOf(
                TextAnchor(0, 0, 0, 1, "a"),
                TextAnchor(0, 0, 2, 3, "b"),
            ),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    public fun outOfOrderAnchorsAreRejected() {
        TextSelection(
            listOf(
                TextAnchor(0, 2, 0, 1, "a"),
                TextAnchor(0, 1, 0, 1, "b"),
            ),
        )
    }
}
