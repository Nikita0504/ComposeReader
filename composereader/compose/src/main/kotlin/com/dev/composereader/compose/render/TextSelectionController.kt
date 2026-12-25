package com.dev.composereader.compose.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import com.dev.composereader.compose.selection.DocumentPosition
import com.dev.composereader.compose.selection.buildTextSelection
import com.dev.composereader.compose.selection.selectableTextOrNull
import com.dev.composereader.compose.selection.wordRangeAt
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextSelection

internal data class RenderedTextBlock(
    val key: BlockKey,
    val text: String,
    val layout: TextLayoutResult,
    val coordinates: LayoutCoordinates,
)

internal data class SelectionGesture(
    val baseStart: DocumentPosition,
    val baseEnd: DocumentPosition,
    val initialSelection: TextSelection,
)

internal class TextSelectionController(
    private val sectionBlocksProvider: (Int) -> List<TextBlock>?,
) {
    private val blocks: MutableMap<BlockKey, RenderedTextBlock> = mutableMapOf()
    private var viewportCoordinates: LayoutCoordinates? = null

    var isSelecting: Boolean = false

    fun updateBlock(block: RenderedTextBlock) {
        blocks[block.key] = block
    }

    fun removeBlock(key: BlockKey) {
        blocks.remove(key)
    }

    fun updateViewport(coordinates: LayoutCoordinates?) {
        viewportCoordinates = coordinates
    }

    fun viewportBoundsInWindow(): Rect? = viewportCoordinates?.let(::boundsOf)

    fun startSelection(
        key: BlockKey,
        text: String,
        layout: TextLayoutResult,
        localPosition: Offset,
    ): SelectionGesture? {
        val offset: Int = layout.getOffsetForPosition(clampToLayout(localPosition, layout))
        val word: IntRange = wordRangeAt(text, offset) ?: return null
        val baseStart = DocumentPosition(key.sectionIndex, key.blockIndex, word.first)
        val baseEnd = DocumentPosition(key.sectionIndex, key.blockIndex, word.last + 1)
        val initialSelection: TextSelection = buildSelection(baseStart, baseEnd) ?: return null
        return SelectionGesture(
            baseStart = baseStart,
            baseEnd = baseEnd,
            initialSelection = initialSelection,
        )
    }

    fun selectionAt(gesture: SelectionGesture, windowPosition: Offset): TextSelection? {
        val target: BlockTarget = targetAt(windowPosition) ?: return null
        val position = DocumentPosition(
            sectionIndex = target.key.sectionIndex,
            blockIndex = target.key.blockIndex,
            offset = target.offset,
        )
        return when {
            position < gesture.baseStart -> buildSelection(position, gesture.baseEnd)
            position > gesture.baseEnd -> buildSelection(gesture.baseStart, position)
            else -> buildSelection(gesture.baseStart, gesture.baseEnd)
        }
    }

    private fun buildSelection(start: DocumentPosition, end: DocumentPosition): TextSelection? =
        buildTextSelection(
            startInput = start,
            endInput = end,
            blocksInSection = ::blocksInSection,
        )

    private fun targetAt(windowPosition: Offset): BlockTarget? {
        if (blocks.isEmpty()) return null
        val positioned: List<Pair<RenderedTextBlock, Rect>> = blocks.values.map { block: RenderedTextBlock ->
            block to boundsOf(block.coordinates)
        }
        val chosen: RenderedTextBlock = positioned.firstOrNull { (_, bounds) ->
            bounds.contains(windowPosition)
        }?.first ?: positioned.minByOrNull { (_, bounds) ->
            distanceSquared(windowPosition, bounds)
        }?.first ?: return null

        val origin: Offset = chosen.coordinates.localToWindow(Offset.Zero)
        val local = Offset(
            x = windowPosition.x - origin.x,
            y = windowPosition.y - origin.y,
        )
        return BlockTarget(
            key = chosen.key,
            offset = chosen.layout.getOffsetForPosition(clampToLayout(local, chosen.layout)),
        )
    }

    private fun blocksInSection(sectionIndex: Int): Map<Int, String> {
        val provided: List<TextBlock>? = sectionBlocksProvider(sectionIndex)
        if (provided != null) {
            return provided.mapIndexedNotNull { index: Int, block: TextBlock ->
                val text: String = block.selectableTextOrNull() ?: return@mapIndexedNotNull null
                index to text
            }.toMap()
        }
        return blocks.values
            .filter { block: RenderedTextBlock -> block.key.sectionIndex == sectionIndex }
            .sortedBy { block: RenderedTextBlock -> block.key.blockIndex }
            .associate { block: RenderedTextBlock -> block.key.blockIndex to block.text }
    }
}

private data class BlockTarget(
    val key: BlockKey,
    val offset: Int,
)

private fun boundsOf(coordinates: LayoutCoordinates): Rect {
    val origin: Offset = coordinates.localToWindow(Offset.Zero)
    return Rect(
        left = origin.x,
        top = origin.y,
        right = origin.x + coordinates.size.width,
        bottom = origin.y + coordinates.size.height,
    )
}

private fun distanceSquared(point: Offset, rect: Rect): Float {
    val dx: Float = when {
        point.x < rect.left -> rect.left - point.x
        point.x > rect.right -> point.x - rect.right
        else -> 0f
    }
    val dy: Float = when {
        point.y < rect.top -> rect.top - point.y
        point.y > rect.bottom -> point.y - rect.bottom
        else -> 0f
    }
    return dx * dx + dy * dy
}

private fun clampToLayout(position: Offset, layout: TextLayoutResult): Offset {
    val maxX: Float = (layout.size.width - 1).coerceAtLeast(0).toFloat()
    val maxY: Float = (layout.size.height - 1).coerceAtLeast(0).toFloat()
    return Offset(
        x = position.x.coerceIn(0f, maxX),
        y = position.y.coerceIn(0f, maxY),
    )
}
