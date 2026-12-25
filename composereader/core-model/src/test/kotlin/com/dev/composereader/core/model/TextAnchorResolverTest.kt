package com.dev.composereader.core.model

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

public class TextAnchorResolverTest {

    @Test
    public fun exactPositionMatchIsKeptAndContextIsRefreshed() {
        val anchor = TextAnchor(
            sectionIndex = 0,
            blockIndex = 0,
            start = 0,
            end = 5,
            selectedText = "hello",
            contextBefore = null,
            contextAfter = "old",
        )

        val resolved = TextAnchorResolver.resolveInBlock(anchor, "hello world")

        assertNotNull(resolved)
        assertEquals(0, resolved?.start)
        assertEquals(5, resolved?.end)
        assertEquals("hello", resolved?.selectedText)
        assertNull(resolved?.contextBefore)
        assertEquals(" world", resolved?.contextAfter)
    }

    @Test
    public fun shiftedQuoteIsFoundByText() {
        val anchor = TextAnchor(
            sectionIndex = 3,
            blockIndex = 2,
            start = 0,
            end = 5,
            selectedText = "hello",
        )

        val resolved = TextAnchorResolver.resolveInBlock(anchor, "prefix hello suffix")

        assertNotNull(resolved)
        assertEquals(3, resolved?.sectionIndex)
        assertEquals(2, resolved?.blockIndex)
        assertEquals(7, resolved?.start)
        assertEquals(12, resolved?.end)
        assertEquals("prefix ", resolved?.contextBefore)
        assertEquals(" suffix", resolved?.contextAfter)
    }

    @Test
    public fun duplicateQuoteIsDisambiguatedByContext() {
        val anchor = TextAnchor(
            sectionIndex = 0,
            blockIndex = 0,
            start = 10,
            end = 13,
            selectedText = "cat",
            contextBefore = "one ",
            contextAfter = " two",
        )

        val resolved = TextAnchorResolver.resolveInBlock(anchor, "cat one cat two")

        assertNotNull(resolved)
        assertEquals(8, resolved?.start)
        assertEquals(11, resolved?.end)
        assertEquals("cat one ", resolved?.contextBefore)
        assertEquals(" two", resolved?.contextAfter)
    }

    @Test
    public fun ambiguousDuplicateWithoutContextReturnsNull() {
        val anchor = TextAnchor(
            sectionIndex = 0,
            blockIndex = 0,
            start = 0,
            end = 3,
            selectedText = "cat",
        )

        assertNull(TextAnchorResolver.resolveInBlock(anchor, "x cat cat"))

        val contextual = anchor.copy(contextBefore = "x ", contextAfter = " cat")
        assertNotNull(TextAnchorResolver.resolveInBlock(contextual, "x cat cat"))
    }

    @Test
    public fun resolveInSectionCanMoveAnchorToAnotherBlock() {
        val blocks: List<TextBlock> = listOf(
            TextBlock.Paragraph("intro"),
            TextBlock.Image(ref = "cover"),
            TextBlock.Paragraph("second with target"),
        )
        val anchor = TextAnchor(
            sectionIndex = 0,
            blockIndex = 0,
            start = 0,
            end = 6,
            selectedText = "target",
        )

        val resolved = TextAnchorResolver.resolveInSection(
            anchor = anchor,
            sectionIndex = 4,
            blocks = blocks,
        )

        assertNotNull(resolved)
        assertEquals(4, resolved?.sectionIndex)
        assertEquals(2, resolved?.blockIndex)
        assertEquals(12, resolved?.start)
        assertEquals(18, resolved?.end)
        assertEquals("second with ", resolved?.contextBefore)
        assertNull(resolved?.contextAfter)
    }

    @Test
    public fun resolveInSectionTiePrefersOriginalBlock() {
        val blocks: List<TextBlock> = listOf(
            TextBlock.Paragraph("word"),
            TextBlock.Paragraph("word"),
            TextBlock.Paragraph("word"),
        )
        val anchor = TextAnchor(
            sectionIndex = 0,
            blockIndex = 1,
            start = 0,
            end = 4,
            selectedText = "word",
        )

        val resolved = TextAnchorResolver.resolveInSection(anchor, sectionIndex = 0, blocks = blocks)

        assertNotNull(resolved)
        assertEquals(1, resolved?.blockIndex)
    }

    @Test
    public fun resolveInBookSearchesNearbySections() {
        val book = TextBook(
            metadata = BookMetadata(title = "Resolution"),
            toc = emptyList(),
            sectionCount = 3,
            sectionLoader = { index: Int ->
                when (index) {
                    0 -> listOf(TextBlock.Paragraph("nothing here"))
                    1 -> listOf(TextBlock.Paragraph("target here"))
                    else -> listOf(TextBlock.Paragraph("tail"))
                }
            },
        )
        val anchor = TextAnchor(
            sectionIndex = 0,
            blockIndex = 0,
            start = 0,
            end = 6,
            selectedText = "target",
        )

        val resolved = runSuspend { TextAnchorResolver.resolveInBook(anchor, book, maxSectionDistance = 1) }

        assertNotNull(resolved)
        assertEquals(1, resolved?.sectionIndex)
        assertEquals(0, resolved?.blockIndex)
        assertEquals(" here", resolved?.contextAfter)
        assertNull(runSuspend { TextAnchorResolver.resolveInBook(anchor, book, maxSectionDistance = 0) })
    }

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(
            object : Continuation<T> {
                override val context = EmptyCoroutineContext

                override fun resumeWith(result: Result<T>) {
                    outcome = result
                }
            },
        )
        val completed: Result<T> = outcome ?: error("Suspend block did not complete synchronously")
        return completed.getOrThrow()
    }
}
