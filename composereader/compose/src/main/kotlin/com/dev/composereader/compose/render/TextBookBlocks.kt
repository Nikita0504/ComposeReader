package com.dev.composereader.compose.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook

@Composable
internal fun BlockContent(
    book: TextBook,
    bookId: Int,
    block: TextBlock,
    highlights: List<TextHighlight>,
    paragraphStyle: TextStyle,
    headingColor: Color,
    headingFontFamily: FontFamily?,
    textAlign: TextAlign,
    onLinkClick: ((String) -> Unit)?,
) {
    when (block) {
        is TextBlock.Paragraph -> {
            val text: AnnotatedString = remember(block.text, block.spans, highlights, onLinkClick) {
                buildBlockAnnotatedString(
                    text = block.text,
                    spans = block.spans,
                    highlights = highlights,
                    onLinkClick = onLinkClick,
                )
            }
            Text(text = text, style = paragraphStyle)
        }

        is TextBlock.Heading -> {
            val baseStyle: TextStyle = when (block.level) {
                1 -> MaterialTheme.typography.headlineMedium
                2 -> MaterialTheme.typography.headlineSmall
                3 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            }
            val text: AnnotatedString = remember(block.text, highlights) {
                buildBlockAnnotatedString(
                    text = block.text,
                    spans = emptyList(),
                    highlights = highlights,
                    onLinkClick = null,
                )
            }
            Text(
                text = text,
                style = baseStyle.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = headingColor,
                    fontFamily = headingFontFamily ?: baseStyle.fontFamily,
                    textAlign = textAlign,
                ),
            )
        }

        is TextBlock.Image -> BookImage(book = book, bookId = bookId, ref = block.ref, alt = block.alt)
    }
}
