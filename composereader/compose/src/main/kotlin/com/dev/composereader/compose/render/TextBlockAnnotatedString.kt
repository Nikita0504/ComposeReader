package com.dev.composereader.compose.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextSpan

internal fun buildBlockAnnotatedString(
    text: String,
    spans: List<TextSpan>,
    highlights: List<TextHighlight>,
    onLinkClick: ((String) -> Unit)?,
    selection: TextAnchor? = null,
    selectionBackgroundColor: Color = Color.Unspecified,
    selectionTextColor: Color = Color.Unspecified,
): AnnotatedString = buildAnnotatedString {
    append(text)

    // Highlights go first so semantic spans (links, bold, italic) keep precedence.
    for (highlight: TextHighlight in highlights) {
        if (highlight.backgroundColor == Color.Unspecified &&
            highlight.textColor == Color.Unspecified &&
            !highlight.underline
        ) {
            continue
        }
        val start: Int = highlight.anchor.start.coerceIn(0, text.length)
        val end: Int = highlight.anchor.end.coerceIn(start, text.length)
        if (end <= start) continue
        addStyle(highlight.toSpanStyle(), start, end)
    }

    if (selection != null) {
        val start: Int = selection.start.coerceIn(0, text.length)
        val end: Int = selection.end.coerceIn(start, text.length)
        if (end > start &&
            (selectionBackgroundColor != Color.Unspecified || selectionTextColor != Color.Unspecified)
        ) {
            addStyle(
                SpanStyle(
                    background = selectionBackgroundColor,
                    color = selectionTextColor,
                ),
                start,
                end,
            )
        }
    }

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

private fun TextHighlight.toSpanStyle(): SpanStyle = SpanStyle(
    background = backgroundColor,
    color = textColor,
    textDecoration = if (underline) TextDecoration.Underline else null,
)
