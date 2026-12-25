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
import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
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
        var actionAnchor: TextAnchor? = null
        val changes: MutableList<TextAnchor?> = mutableListOf()

        rule.setContent {
            val readerState = rememberReaderState()
            state = readerState
            ReaderHost(
                book = book,
                registry = ReaderRegistry(renderers = listOf(TextBookRenderer())),
                state = readerState,
                selectionActions = listOf(SelectionAction(id = "copy", label = "Copy")),
                onSelectionChange = { selection: TextAnchor? -> changes += selection },
                onSelectionAction = { _: SelectionAction, anchor: TextAnchor -> actionAnchor = anchor },
                modifier = Modifier.fillMaxSize(),
            )
        }

        rule.waitForIdle()
        rule.onNodeWithText("Hello world").performTouchInput { longClick() }
        rule.waitUntil(timeoutMillis = 5_000) { state.activeSelection != null }

        val selected: TextAnchor? = state.activeSelection
        assertNotNull(selected)
        assertTrue(selected?.selectedText?.isNotEmpty() == true)
        assertEquals(0, selected?.sectionIndex)
        assertEquals(0, selected?.blockIndex)

        rule.onNodeWithText("Copy").assertIsDisplayed().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            actionAnchor != null && state.activeSelection == null
        }
        assertEquals(selected, actionAnchor)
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

        val selected: TextAnchor = state.activeSelection
            ?: error("Selection was not created")
        assertEquals(0, selected.start)
        assertTrue(selected.end > 5)
        assertTrue(selected.selectedText.startsWith("Hello"))
        assertEquals("Hello world".substring(selected.start, selected.end), selected.selectedText)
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
