package com.dev.composereader.compose.selection

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dev.composereader.compose.host.ReaderHost
import com.dev.composereader.compose.host.rememberReaderState
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.TextBookRenderer
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TextSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
public class TextSelectionTest {

    @get:Rule
    public val rule = createComposeRule()

    @Test
    public fun longPressSelectsTextAndActionCallbackClearsSelection() {
        val book = testBook()
        lateinit var state: ReaderState
        var actionSelection: TextSelection? = null
        val changes: MutableList<TextSelection?> = mutableListOf()

        rule.setContent {
            val readerState = rememberReaderState()
            state = readerState
            ReaderHost(
                book = book,
                registry = ReaderRegistry(renderers = listOf(TextBookRenderer())),
                state = readerState,
                selectionActions = listOf(SelectionAction(id = "copy", label = "Copy")),
                onSelectionChange = { selection: TextSelection? -> changes += selection },
                onSelectionAction = { _: SelectionAction, selection: TextSelection ->
                    actionSelection = selection
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        rule.waitForIdle()
        rule.onNodeWithText("Hello world").performTouchInput { longClick() }
        rule.waitUntil(timeoutMillis = 5_000) { state.activeSelection != null }

        val selected: TextSelection = state.activeSelection
            ?: error("Selection was not created")
        val anchor = selected.anchors.single()
        assertTrue(anchor.selectedText.isNotEmpty())
        assertEquals(0, anchor.sectionIndex)
        assertEquals(0, anchor.blockIndex)

        rule.onNodeWithText("Copy").assertIsDisplayed().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            actionSelection != null && state.activeSelection == null
        }
        assertEquals(selected, actionSelection)
        rule.waitUntil(timeoutMillis = 5_000) {
            changes.isNotEmpty() && changes.last() == null
        }
        assertNull(state.activeSelection)
    }

    @Test
    public fun dragAfterLongPressExtendsSelection() {
        val book = testBook()
        lateinit var state: ReaderState

        rule.setContent {
            val readerState = rememberReaderState()
            state = readerState
            ReaderHost(
                book = book,
                registry = ReaderRegistry(renderers = listOf(TextBookRenderer())),
                state = readerState,
                modifier = Modifier.fillMaxSize(),
            )
        }

        rule.waitForIdle()
        rule.onNodeWithText("Hello world").performTouchInput {
            down(Offset(x = 2f, y = center.y))
            advanceEventTime(600)
            moveTo(Offset(x = center.x + 100f, y = center.y))
            up()
        }
        rule.waitUntil(timeoutMillis = 5_000) { state.activeSelection != null }

        val selection: TextSelection = state.activeSelection
            ?: error("Selection was not created")
        val anchor = selection.anchors.single()
        assertEquals(0, anchor.start)
        assertTrue(anchor.end > 5)
        assertTrue(anchor.selectedText.startsWith("Hello"))
        assertEquals("Hello world".substring(anchor.start, anchor.end), anchor.selectedText)
    }

    @Test
    public fun dragAcrossBlocksCreatesMultiBlockSelectionWithSingleMenu() {
        val book = testBook()
        lateinit var state: ReaderState

        rule.setContent {
            val readerState = rememberReaderState()
            state = readerState
            ReaderHost(
                book = book,
                registry = ReaderRegistry(renderers = listOf(TextBookRenderer())),
                state = readerState,
                selectionActions = listOf(SelectionAction(id = "copy", label = "Copy")),
                modifier = Modifier.fillMaxSize(),
            )
        }

        rule.waitForIdle()
        val firstBounds = rule.onNodeWithText("Hello world").fetchSemanticsNode().boundsInRoot
        val secondBounds = rule.onNodeWithText("Second paragraph").fetchSemanticsNode().boundsInRoot

        rule.onNodeWithText("Hello world").performTouchInput {
            down(Offset(x = 2f, y = center.y))
            advanceEventTime(600)
            moveTo(
                Offset(
                    x = secondBounds.center.x - firstBounds.left,
                    y = secondBounds.center.y - firstBounds.top,
                ),
            )
            up()
        }
        rule.waitUntil(timeoutMillis = 5_000) { state.activeSelection != null }

        val selection: TextSelection = state.activeSelection
            ?: error("Selection was not created")
        assertEquals(2, selection.anchors.size)
        assertEquals(0, selection.anchors.first().blockIndex)
        assertEquals(1, selection.anchors.last().blockIndex)
        assertTrue(selection.anchors.first().selectedText.startsWith("Hello"))
        assertTrue(selection.anchors.last().selectedText.isNotEmpty())
        assertEquals(
            selection.anchors.joinToString("\n") { anchor -> anchor.selectedText },
            selection.selectedText,
        )
        rule.onNodeWithText("Copy").assertIsDisplayed()
    }

    @Test
    public fun dragAcrossSectionsCreatesSelectionAcrossSections() {
        val book = TextBook(
            metadata = BookMetadata(title = "Sections"),
            toc = emptyList(),
            sectionCount = 2,
            sectionLoader = { index: Int ->
                listOf(TextBlock.Paragraph("Section $index paragraph"))
            },
        )
        lateinit var state: ReaderState

        rule.setContent {
            val readerState = rememberReaderState()
            state = readerState
            ReaderHost(
                book = book,
                registry = ReaderRegistry(renderers = listOf(TextBookRenderer())),
                state = readerState,
                modifier = Modifier.fillMaxSize(),
            )
        }

        rule.waitForIdle()
        val firstBounds = rule.onNodeWithText("Section 0 paragraph").fetchSemanticsNode().boundsInRoot
        val secondBounds = rule.onNodeWithText("Section 1 paragraph").fetchSemanticsNode().boundsInRoot

        rule.onNodeWithText("Section 0 paragraph").performTouchInput {
            down(Offset(x = 2f, y = center.y))
            advanceEventTime(600)
            moveTo(
                Offset(
                    x = secondBounds.center.x - firstBounds.left,
                    y = secondBounds.center.y - firstBounds.top,
                ),
            )
            up()
        }
        rule.waitUntil(timeoutMillis = 5_000) { state.activeSelection != null }

        val selection: TextSelection = state.activeSelection
            ?: error("Selection was not created")
        assertEquals(2, selection.anchors.size)
        assertEquals(listOf(0, 1), selection.anchors.map { it.sectionIndex })
        assertEquals(
            selection.anchors.joinToString("\n") { anchor -> anchor.selectedText },
            selection.selectedText,
        )
    }

    @Test
    public fun tapOutsideSelectionClearsIt() {
        val book = testBook()
        lateinit var state: ReaderState

        rule.setContent {
            val readerState = rememberReaderState()
            state = readerState
            ReaderHost(
                book = book,
                registry = ReaderRegistry(renderers = listOf(TextBookRenderer())),
                state = readerState,
                modifier = Modifier.fillMaxSize(),
            )
        }

        rule.waitForIdle()
        rule.onNodeWithText("Hello world").performTouchInput { longClick() }
        rule.waitUntil(timeoutMillis = 5_000) { state.activeSelection != null }

        rule.onNodeWithText("Second paragraph").performClick()
        rule.waitUntil(timeoutMillis = 5_000) { state.activeSelection == null }
        assertNull(state.activeSelection)
    }

    private fun testBook(): TextBook = TextBook(
        metadata = BookMetadata(title = "Selection"),
        toc = emptyList(),
        sectionCount = 1,
        sectionLoader = { _: Int ->
            listOf(
                TextBlock.Paragraph("Hello world"),
                TextBlock.Paragraph("Second paragraph"),
            )
        },
    )
}
