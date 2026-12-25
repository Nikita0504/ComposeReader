package com.dev.composereader.compose.selection

import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

public class TextSelectionRangeTest {

    @Test
    public fun rangeInsideOneBlockProducesSingleAnchor() {
        val blocks: Map<Int, Map<Int, String>> = mapOf(
            0 to mapOf(0 to "hello world"),
        )
        val selection = buildTextSelection(
            startInput = DocumentPosition(0, 0, 2),
            endInput = DocumentPosition(0, 0, 7),
            blocksInSection = { section -> blocks[section].orEmpty() },
        )

        assertEquals(1, selection?.anchors?.size)
        assertEquals("llo w", selection?.selectedText)
        assertEquals(2, selection?.anchors?.single()?.start)
        assertEquals(7, selection?.anchors?.single()?.end)
    }

    @Test
    public fun rangeAcrossBlocksSelectsPartialEndsAndWholeMiddleBlocks() {
        val blocks: Map<Int, Map<Int, String>> = mapOf(
            0 to mapOf(
                0 to "first block",
                1 to "whole middle",
                2 to "last block",
            ),
        )
        val selection = buildTextSelection(
            startInput = DocumentPosition(0, 0, 6),
            endInput = DocumentPosition(0, 2, 4),
            blocksInSection = { section -> blocks[section].orEmpty() },
        )

        assertEquals(3, selection?.anchors?.size)
        assertEquals(listOf("block", "whole middle", "last"), selection?.anchors?.map { it.selectedText })
        assertEquals(listOf(0, 1, 2), selection?.anchors?.map { it.blockIndex })
        assertEquals("block\nwhole middle\nlast", selection?.selectedText)
    }

    @Test
    public fun rangeAcrossSectionsSkipsEmptyAndNonTextBlocks() {
        val sections: Map<Int, Map<Int, String>> = mapOf(
            0 to mapOf(0 to "start", 1 to "full"),
            1 to mapOf(1 to "second section"),
        )
        val selection = buildTextSelection(
            startInput = DocumentPosition(0, 0, 2),
            endInput = DocumentPosition(1, 1, 6),
            blocksInSection = { section -> sections[section].orEmpty() },
        )

        assertEquals(3, selection?.anchors?.size)
        assertEquals(listOf("art", "full", "second"), selection?.anchors?.map { it.selectedText })
        assertEquals(listOf(0, 0, 1), selection?.anchors?.map { it.sectionIndex })
        assertEquals(listOf(0, 1, 1), selection?.anchors?.map { it.blockIndex })
    }

    @Test
    public fun reversedPositionsAreNormalized() {
        val blocks: Map<Int, Map<Int, String>> = mapOf(
            0 to mapOf(0 to "alpha", 1 to "beta"),
        )
        val selection = buildTextSelection(
            startInput = DocumentPosition(0, 1, 2),
            endInput = DocumentPosition(0, 0, 3),
            blocksInSection = { section -> blocks[section].orEmpty() },
        )

        assertEquals(listOf("ha", "be"), selection?.anchors?.map { it.selectedText })
        assertEquals("ha\nbe", selection?.selectedText)
    }

    @Test
    public fun selectionContainsOnlyPositionsInsideAnchorRanges() {
        val selection = TextSelection(
            listOf(
                TextAnchor(0, 0, 1, 4, "abc"),
                TextAnchor(1, 2, 0, 2, "de"),
            ),
        )

        assertTrue(selection.contains(DocumentPosition(0, 0, 1)))
        assertTrue(selection.contains(DocumentPosition(0, 0, 3)))
        assertFalse(selection.contains(DocumentPosition(0, 0, 4)))
        assertFalse(selection.contains(DocumentPosition(0, 1, 1)))
        assertTrue(selection.contains(DocumentPosition(1, 2, 1)))
        assertEquals(DocumentPosition(0, 0, 1), selection.startPosition())
        assertEquals(DocumentPosition(1, 2, 2), selection.endPosition())
    }

    @Test
    public fun emptyRangeReturnsNull() {
        val selection = buildTextSelection(
            startInput = DocumentPosition(0, 0, 3),
            endInput = DocumentPosition(0, 0, 3),
            blocksInSection = { mapOf(0 to "abc") },
        )

        assertNull(selection)
    }
}
