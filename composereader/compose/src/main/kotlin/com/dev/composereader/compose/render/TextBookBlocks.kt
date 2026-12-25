package com.dev.composereader.compose.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TextSpan

@Composable
internal fun BlockContent(
    book: TextBook,
    bookId: Int,
    block: TextBlock,
    paragraphStyle: TextStyle,
    headingColor: Color,
    headingFontFamily: FontFamily?,
    textAlign: TextAlign,
    onLinkClick: ((String) -> Unit)?,
) {
    when (block) {
        is TextBlock.Paragraph -> {
            val text: AnnotatedString = remember(block.text, block.spans, onLinkClick) {
                toAnnotatedString(block.text, block.spans, onLinkClick)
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
            Text(
                text = block.text,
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

private fun toAnnotatedString(
    text: String,
    spans: List<TextSpan>,
    onLinkClick: ((String) -> Unit)?,
): AnnotatedString = buildAnnotatedString {
    append(text)
    for (span: TextSpan in spans) {
        val spanStyle: SpanStyle = when (span.type) {
            SpanType.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
            SpanType.Italic -> SpanStyle(fontStyle = FontStyle.Italic)
            SpanType.Link -> SpanStyle(color = Color(0xFF1565C0), textDecoration = TextDecoration.Underline)
            SpanType.Strikethrough -> SpanStyle(textDecoration = TextDecoration.LineThrough)
        }
        val start: Int = span.start.coerceIn(0, text.length)
        val end: Int = span.end.coerceIn(start, text.length)
        if (end <= start) continue

        val href: String? = span.href
        if (span.type == SpanType.Link && href != null) {
            if (href.startsWith("http://") || href.startsWith("https://")) {
                addLink(LinkAnnotation.Url(href, styles = TextLinkStyles(style = spanStyle)), start, end)
            } else {
                addLink(
                    LinkAnnotation.Clickable(
                        tag = href,
                        styles = TextLinkStyles(style = spanStyle),
                        linkInteractionListener = { onLinkClick?.invoke(href) },
                    ),
                    start,
                    end,
                )
            }
        } else {
            addStyle(spanStyle, start, end)
        }
    }
}
