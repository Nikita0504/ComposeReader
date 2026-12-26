package com.dev.composereader.compose.state

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dev.composereader.compose.host.ReaderHost
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.TextBookRenderer
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

public class ReaderRestorationTest {
    @get:Rule
    public val rule = createComposeRule()

    private val registry = ReaderRegistry(renderers = listOf(TextBookRenderer()))

    private fun book(label: String) = TextBook(
        metadata = BookMetadata(title = label),
        toc = emptyList(),
        sectionCount = 1,
        sectionLoader = { List(40) { TextBlock.Paragraph("$label$it") } },
    )

    @Test
    public fun replacingBookReloadsVisibleSection() {
        var current by mutableStateOf(book("old"))
        rule.setContent { ReaderHost(current, registry) }
        rule.onNodeWithText("old0").assertIsDisplayed()
        rule.runOnIdle { current = book("new") }
        rule.onNodeWithText("new0").assertIsDisplayed()
        rule.onNodeWithText("old0").assertDoesNotExist()
    }

    @Test
    public fun singleSectionStartsAtZeroAndUsesConfiguredSpacing() {
        val state = ReaderState()
        val current = book("row")
        rule.setContent {
            ReaderHost(current, registry, state = state, style = ReaderStyle(paragraphSpacing = 24.dp))
        }
        rule.waitUntil(5000) { state.locator.progress != null }
        assertEquals(0f, state.locator.progress)
        val first = rule.onNodeWithText("row0").fetchSemanticsNode().boundsInRoot
        val second = rule.onNodeWithText("row1").fetchSemanticsNode().boundsInRoot
        assertEquals(with(rule.density) { 24.dp.toPx() }, second.top - first.bottom, 1f)
    }

    @Test
    public fun tracksLineInsideParagraphAndReachesEnd() {
        val lines = List(60) { "line$it" }
        val text = lines.joinToString("\n")
        val current = TextBook(
            metadata = BookMetadata(),
            toc = emptyList(),
            sectionCount = 1,
            sectionLoader = { listOf(TextBlock.Paragraph(text)) },
        )
        val target = text.indexOf("line25")
        val state = ReaderState(Locator(0, target))
        var end by mutableStateOf(false)
        rule.setContent {
            ReaderHost(current, registry, Modifier.size(230.dp, 180.dp), state)
            LaunchedEffect(end) { if (end) state.goTo(Locator(0, text.lastIndex)) }
        }
        rule.waitUntil(5000) { state.locator.progress != null }
        rule.runOnIdle {
            assertEquals(target, state.locator.offset)
            assertEquals(target.toFloat() / text.length, state.locator.progress)
            end = true
        }
        rule.waitUntil(5000) { state.locator.progress == 1f }
    }

    @Test
    public fun restoresCharacterAfterFontChangeAndJump() {
        val current = book("row")
        val state = ReaderState(Locator(0, 40))
        var large by mutableStateOf(false)
        var jump by mutableStateOf(false)
        rule.setContent {
            val style = if (large) ReaderStyle(fontSize = 24.sp, lineHeight = 40.sp) else ReaderStyle()
            ReaderHost(current, registry, Modifier.size(230.dp, 180.dp), state, style)
            LaunchedEffect(jump) { if (jump) state.goTo(Locator(0, 90)) }
        }
        rule.onNodeWithText("row10").assertIsDisplayed()
        rule.runOnIdle { large = true }
        rule.onNodeWithText("row10").assertIsDisplayed()
        rule.runOnIdle { jump = true }
        rule.onNodeWithText("row20").assertIsDisplayed()
        rule.runOnIdle { assertEquals(90, state.locator.offset) }
    }
}
