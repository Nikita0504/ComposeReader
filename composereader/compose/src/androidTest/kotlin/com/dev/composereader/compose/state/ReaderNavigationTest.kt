package com.dev.composereader.compose.state

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dev.composereader.compose.host.ReaderHost
import com.dev.composereader.compose.host.rememberReaderState
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.TextBookRenderer
import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
public class ReaderNavigationTest {

    @get:Rule
    public val rule = createComposeRule()

    @Test
    public fun `goToSection and next previous update list and locator`() {
        val book = testBook()
        var action by mutableStateOf(0)
        lateinit var state: ReaderState

        rule.setContent {
            val readerState = rememberReaderState()
            state = readerState
            LaunchedEffect(action) {
                when (action) {
                    1 -> readerState.goToSection(10)
                    2 -> readerState.nextSection()
                    3 -> readerState.previousSection()
                }
            }
            ReaderHost(
                book = book,
                registry = ReaderRegistry(renderers = listOf(TextBookRenderer())),
                state = readerState,
                modifier = Modifier.fillMaxSize(),
            )
        }

        rule.runOnUiThread { action = 1 }
        rule.waitUntil(timeoutMillis = 5_000) {
            state.locator.sectionIndex == 10 && state.listState.firstVisibleItemIndex == 10
        }
        rule.runOnUiThread { assertEquals(10, state.locator.sectionIndex) }

        rule.runOnUiThread { action = 2 }
        rule.waitUntil(timeoutMillis = 5_000) { state.locator.sectionIndex == 11 }
        rule.runOnUiThread { assertEquals(11, state.listState.firstVisibleItemIndex) }

        rule.runOnUiThread { action = 3 }
        rule.waitUntil(timeoutMillis = 5_000) { state.locator.sectionIndex == 10 }
        rule.runOnUiThread { assertEquals(10, state.listState.firstVisibleItemIndex) }
    }

    private fun testBook(): TextBook = TextBook(
        metadata = BookMetadata(title = "Navigation"),
        toc = emptyList(),
        sectionCount = 20,
        sectionLoader = { index: Int ->
            List(size = 8) { block: Int ->
                TextBlock.Paragraph("Section $index paragraph $block with enough text to scroll.")
            }
        },
    )
}
