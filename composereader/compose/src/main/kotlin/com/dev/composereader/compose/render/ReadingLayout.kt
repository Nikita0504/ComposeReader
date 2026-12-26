package com.dev.composereader.compose.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import com.dev.composereader.compose.selection.selectableTextOrNull
import com.dev.composereader.core.model.TextBlock
import kotlin.math.roundToInt

internal data class SectionLayout(
    val index: Int,
    val blocks: List<TextBlock>,
    val coordinates: LayoutCoordinates,
) {
    fun resolve(rendered: Map<BlockKey, RenderedTextBlock>): ReadingLayout? {
        if (!coordinates.isAttached) return null
        val paragraphs = mutableListOf<ParagraphLayout>()
        var start = 0
        blocks.forEachIndexed { i, block ->
            val text = block.selectableTextOrNull() ?: return@forEachIndexed
            if (text.isEmpty()) return@forEachIndexed
            val item = rendered[BlockKey(index, i)] ?: return null
            if (!item.coordinates.isAttached) return null
            val top = coordinates.localPositionOf(item.coordinates, Offset.Zero).y
            paragraphs.add(ParagraphLayout(start, top, item.layout))
            start += text.length
        }
        return ReadingLayout(paragraphs, start)
    }
}

internal data class ParagraphLayout(val start: Int, val top: Float, val text: TextLayoutResult)

internal class ReadingLayout(private val paragraphs: List<ParagraphLayout>, val length: Int) {
    fun characterAt(scroll: Int): Int {
        val paragraph = paragraphs.firstOrNull { it.top + it.text.size.height > scroll } ?: return length
        val line = paragraph.text.getLineForVerticalPosition((scroll - paragraph.top).coerceAtLeast(0f))
        return paragraph.start + paragraph.text.getLineStart(line)
    }

    fun scrollAt(character: Int): Int {
        if (character <= 0) return 0
        val paragraph = paragraphs.lastOrNull { it.start <= character } ?: return 0
        val offset = character.coerceAtMost(length - 1) - paragraph.start
        val line = paragraph.text.getLineForOffset(offset)
        return (paragraph.top + paragraph.text.getLineTop(line)).roundToInt()
    }
}
