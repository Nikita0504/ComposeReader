package com.dev.composereader.compose.render

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import com.dev.composereader.compose.selection.DocumentPosition
import com.dev.composereader.compose.selection.buildTextSelection
import com.dev.composereader.compose.selection.endPosition
import com.dev.composereader.compose.selection.selectableTextOrNull
import com.dev.composereader.compose.selection.startPosition
import com.dev.composereader.compose.selection.wordRangeAt
import com.dev.composereader.core.model.TextAnchor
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

internal data class SelectionHandlePoint(
    val anchor: Offset,
    val knobCenter: Offset,
)

internal data class SelectionHandles(
    val start: SelectionHandlePoint?,
    val end: SelectionHandlePoint?,
)

internal class TextSelectionController(
    private val sectionBlocksProvider: (Int) -> List<TextBlock>?,
) {
    private val blocks = mutableStateMapOf<BlockKey, RenderedTextBlock>()
    val sections = mutableStateMapOf<Int, SectionLayout>()

    fun layout(index: Int): ReadingLayout? = sections[index]?.resolve(blocks)
    private var viewportCoordinates: LayoutCoordinates? = null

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

    fun startSelectionAt(windowPosition: Offset): SelectionGesture? {
        val position: DocumentPosition = hitTestPosition(windowPosition) ?: return null
        val text: String = blocksInSection(position.sectionIndex)[position.blockIndex] ?: return null
        val word: IntRange = wordRangeAt(text, position.offset) ?: return null
        val baseStart = DocumentPosition(position.sectionIndex, position.blockIndex, word.first)
        val baseEnd = DocumentPosition(position.sectionIndex, position.blockIndex, word.last + 1)
        val initialSelection: TextSelection = buildSelection(baseStart, baseEnd) ?: return null
        return SelectionGesture(
            baseStart = baseStart,
            baseEnd = baseEnd,
            initialSelection = initialSelection,
        )
    }

    fun selectionAt(gesture: SelectionGesture, windowPosition: Offset): TextSelection? {
        val position: DocumentPosition = nearestPosition(windowPosition) ?: return null
        return when {
            position < gesture.baseStart -> buildSelection(position, gesture.baseEnd)
            position > gesture.baseEnd -> buildSelection(gesture.baseStart, position)
            else -> buildSelection(gesture.baseStart, gesture.baseEnd)
        }
    }

    fun selectionBetween(start: DocumentPosition, end: DocumentPosition): TextSelection? =
        buildSelection(start, end)

    fun hitTestPosition(windowPosition: Offset): DocumentPosition? {
        val block: RenderedTextBlock = blocks.values.firstOrNull { candidate: RenderedTextBlock ->
            boundsOf(candidate.coordinates).contains(windowPosition)
        } ?: return null
        return positionInBlock(block, windowPosition)
    }

    fun nearestPosition(windowPosition: Offset): DocumentPosition? {
        if (blocks.isEmpty()) return null
        val positioned: List<Pair<RenderedTextBlock, Rect>> = blocks.values.map { block: RenderedTextBlock ->
            block to boundsOf(block.coordinates)
        }
        val chosen: RenderedTextBlock = positioned.firstOrNull { (_, bounds) ->
            bounds.contains(windowPosition)
        }?.first ?: positioned.minByOrNull { (_, bounds) ->
            distanceSquared(windowPosition, bounds)
        }?.first ?: return null
        return positionInBlock(chosen, windowPosition)
    }

    fun selectionHandles(
        selection: TextSelection,
        knobOffsetPx: Float,
    ): SelectionHandles = SelectionHandles(
        start = handlePoint(
            anchor = selection.anchors.first(),
            atStart = true,
            knobOffsetPx = knobOffsetPx,
        ),
        end = handlePoint(
            anchor = selection.anchors.last(),
            atStart = false,
            knobOffsetPx = knobOffsetPx,
        ),
    )

    private fun handlePoint(
        anchor: TextAnchor,
        atStart: Boolean,
        knobOffsetPx: Float,
    ): SelectionHandlePoint? {
        val block: RenderedTextBlock = blocks[BlockKey(anchor.sectionIndex, anchor.blockIndex)] ?: return null
        if (block.text.isEmpty()) return null
        val charIndex: Int = if (atStart) {
            anchor.start.coerceIn(0, block.text.lastIndex)
        } else {
            (anchor.end - 1).coerceIn(0, block.text.lastIndex)
        }
        val box = block.layout.getBoundingBox(charIndex)
        val origin: Offset = block.coordinates.localToWindow(Offset.Zero)
        val x: Float = origin.x + if (atStart) box.left else box.right
        val topY: Float = origin.y + box.top
        val bottomY: Float = origin.y + box.bottom
        val viewport: Rect? = viewportBoundsInWindow()
        val fitsBelow: Boolean = viewport == null || bottomY + knobOffsetPx <= viewport.bottom
        val fitsAbove: Boolean = viewport == null || topY - knobOffsetPx >= viewport.top
        return if (!fitsBelow && fitsAbove) {
            val base = Offset(x, topY)
            SelectionHandlePoint(anchor = base, knobCenter = Offset(x, base.y - knobOffsetPx))
        } else {
            val base = Offset(x, bottomY)
            SelectionHandlePoint(anchor = base, knobCenter = Offset(x, base.y + knobOffsetPx))
        }
    }

    private fun positionInBlock(block: RenderedTextBlock, windowPosition: Offset): DocumentPosition {
        val origin: Offset = block.coordinates.localToWindow(Offset.Zero)
        val local = Offset(
            x = windowPosition.x - origin.x,
            y = windowPosition.y - origin.y,
        )
        return DocumentPosition(
            sectionIndex = block.key.sectionIndex,
            blockIndex = block.key.blockIndex,
            offset = block.layout.getOffsetForPosition(clampToLayout(local, block.layout)),
        )
    }

    private fun buildSelection(start: DocumentPosition, end: DocumentPosition): TextSelection? =
        buildTextSelection(
            startInput = start,
            endInput = end,
            blocksInSection = ::blocksInSection,
        )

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
