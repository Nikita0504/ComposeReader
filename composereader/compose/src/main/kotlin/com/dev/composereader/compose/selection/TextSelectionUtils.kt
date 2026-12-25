package com.dev.composereader.compose.selection

import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextBlock

internal const val ANCHOR_CONTEXT_LIMIT: Int = TextAnchor.MAX_CONTEXT_LENGTH

internal fun TextBlock.selectableTextOrNull(): String? = when (this) {
    is TextBlock.Paragraph -> text
    is TextBlock.Heading -> text
    is TextBlock.Image -> null
}

/**
 * Builds a [TextAnchor] for [start, end) inside [blockText].
 *
 * Context quotes are trimmed to [ANCHOR_CONTEXT_LIMIT] characters and are always
 * taken from [blockText] only. Returns `null` when the clamped range is empty.
 */
internal fun createTextAnchor(
    sectionIndex: Int,
    blockIndex: Int,
    blockText: String,
    start: Int,
    end: Int,
): TextAnchor? {
    if (blockText.isEmpty()) return null
    val clampedStart: Int = start.coerceIn(0, blockText.length)
    val clampedEnd: Int = end.coerceIn(clampedStart, blockText.length)
    if (clampedEnd <= clampedStart) return null

    val contextStart: Int = (clampedStart - ANCHOR_CONTEXT_LIMIT).coerceAtLeast(0)
    val contextEnd: Int = (clampedEnd + ANCHOR_CONTEXT_LIMIT).coerceAtMost(blockText.length)
    val contextBefore: String? = blockText.substring(contextStart, clampedStart).ifEmpty { null }
    val contextAfter: String? = blockText.substring(clampedEnd, contextEnd).ifEmpty { null }

    return TextAnchor(
        sectionIndex = sectionIndex,
        blockIndex = blockIndex,
        start = clampedStart,
        end = clampedEnd,
        selectedText = blockText.substring(clampedStart, clampedEnd),
        contextBefore = contextBefore,
        contextAfter = contextAfter,
    )
}

/**
 * Returns the inclusive character range of the word-like run around [offset].
 *
 * Word characters are letters and digits. Pressing on punctuation or whitespace
 * selects that single character. Returns `null` for empty text.
 */
internal fun wordRangeAt(text: String, offset: Int): IntRange? {
    if (text.isEmpty()) return null
    val index: Int = offset.coerceIn(0, text.lastIndex)
    if (!text[index].isWordChar()) return index..index

    var start: Int = index
    while (start > 0 && text[start - 1].isWordChar()) {
        start -= 1
    }
    var end: Int = index
    while (end < text.lastIndex && text[end + 1].isWordChar()) {
        end += 1
    }
    return start..end
}

private fun Char.isWordChar(): Boolean = isLetterOrDigit()
