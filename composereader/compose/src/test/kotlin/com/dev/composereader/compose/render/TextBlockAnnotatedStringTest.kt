package com.dev.composereader.compose.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

public class TextBlockAnnotatedStringTest {

    @Test
    public fun `highlight paints background and underline without dropping existing spans`() {
        val text = "Hello world"
        val result: AnnotatedString = buildBlockAnnotatedString(
            text = text,
            spans = listOf(TextSpan(start = 0, end = 5, type = SpanType.Bold)),
            highlights = listOf(
                TextHighlight(
                    anchor = anchor(start = 0, end = 5, text = "Hello"),
                    backgroundColor = Color.Yellow,
                    underline = true,
                ),
            ),
            onLinkClick = null,
        )

        assertEquals(text, result.text)
        assertTrue(
            result.spanStyles.any { range ->
                range.start == 0 && range.end == 5 && range.item.background == Color.Yellow &&
                    range.item.textDecoration == TextDecoration.Underline
            },
        )
        assertTrue(
            result.spanStyles.any { range ->
                range.start == 0 && range.end == 5 && range.item.fontWeight == FontWeight.Bold
            },
        )
    }

    @Test
    public fun `highlight range is clamped to block text and no-op highlight is skipped`() {
        val result: AnnotatedString = buildBlockAnnotatedString(
            text = "abc",
            spans = emptyList(),
            highlights = listOf(
                TextHighlight(
                    anchor = anchor(start = 0, end = 3, text = "abc"),
                    backgroundColor = Color.Unspecified,
                    textColor = Color.Unspecified,
                    underline = false,
                ),
                TextHighlight(
                    anchor = anchor(start = 1, end = 10, text = "bc"),
                    backgroundColor = Color.Cyan,
                ),
            ),
            onLinkClick = null,
        )

        assertEquals(1, result.spanStyles.size)
        assertEquals(1, result.spanStyles.single().start)
        assertEquals(3, result.spanStyles.single().end)
        assertEquals(Color.Cyan, result.spanStyles.single().item.background)
    }

    @Test
    public fun `link annotation is added after highlight spans`() {
        val clicks: MutableList<String> = mutableListOf()
        val result: AnnotatedString = buildBlockAnnotatedString(
            text = "note",
            spans = listOf(TextSpan(start = 0, end = 4, type = SpanType.Link, href = "#n1")),
            highlights = listOf(
                TextHighlight(
                    anchor = anchor(start = 0, end = 4, text = "note"),
                    backgroundColor = Color.Yellow,
                ),
            ),
            onLinkClick = { ref: String -> clicks += ref },
        )

        assertTrue(result.spanStyles.any { it.item.background == Color.Yellow })
        assertEquals(1, result.getLinkAnnotations(start = 0, end = 4).size)
        assertTrue(clicks.isEmpty())
    }

    @Test
    public fun `active selection overlay is applied after highlights and before semantic spans`() {
        val result: AnnotatedString = buildBlockAnnotatedString(
            text = "hello",
            spans = listOf(TextSpan(start = 0, end = 5, type = SpanType.Italic)),
            highlights = listOf(
                TextHighlight(
                    anchor = anchor(start = 0, end = 5, text = "hello"),
                    backgroundColor = Color.Yellow,
                ),
            ),
            onLinkClick = null,
            selection = anchor(start = 1, end = 4, text = "ell"),
            selectionBackgroundColor = Color.Blue,
            selectionTextColor = Color.White,
        )

        val highlightIndex: Int = result.spanStyles.indexOfFirst { range ->
            range.start == 0 && range.end == 5 && range.item.background == Color.Yellow
        }
        val selectionIndex: Int = result.spanStyles.indexOfFirst { range ->
            range.start == 1 && range.end == 4 &&
                range.item.background == Color.Blue && range.item.color == Color.White
        }
        val semanticIndex: Int = result.spanStyles.indexOfFirst { range ->
            range.item.fontStyle == FontStyle.Italic
        }
        assertTrue(highlightIndex >= 0)
        assertTrue(selectionIndex > highlightIndex)
        assertTrue(semanticIndex > selectionIndex)
    }

    private fun anchor(start: Int, end: Int, text: String): TextAnchor = TextAnchor(
        sectionIndex = 0,
        blockIndex = 0,
        start = start,
        end = end,
        selectedText = text,
    )
}
