package com.dev.composereader.compose.render

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import com.dev.composereader.compose.selection.createTextAnchor
import com.dev.composereader.compose.selection.wordRangeAt
import com.dev.composereader.compose.state.ReaderState

internal fun Modifier.textSelectionGestures(
    sectionIndex: Int,
    blockIndex: Int,
    text: String,
    state: ReaderState,
    getLayout: () -> TextLayoutResult?,
    onSelectingChange: (Boolean) -> Unit,
): Modifier = pointerInput(sectionIndex, blockIndex, text, state) {
    awaitEachGesture {
        val down: PointerInputChange = awaitFirstDown(requireUnconsumed = false)
        val longPress: PointerInputChange? = awaitLongPressOrCancellation(down.id)
        if (longPress != null) {
            val layout: TextLayoutResult = getLayout() ?: return@awaitEachGesture
            val word: IntRange = wordRangeAt(
                text = text,
                offset = layout.getOffsetForPosition(longPress.position),
            ) ?: return@awaitEachGesture
            val baseStart: Int = word.first
            val baseEnd: Int = word.last + 1

            onSelectingChange(true)
            try {
                state.updateSelection(
                    createTextAnchor(
                        sectionIndex = sectionIndex,
                        blockIndex = blockIndex,
                        blockText = text,
                        start = baseStart,
                        end = baseEnd,
                    ),
                )
                longPress.consume()
                drag(longPress.id) { change: PointerInputChange ->
                    val currentLayout: TextLayoutResult? = getLayout()
                    if (currentLayout != null) {
                        val offset: Int = currentLayout.getOffsetForPosition(
                            clampToLayout(change.position, currentLayout),
                        )
                        val start: Int = if (offset < baseStart) offset else baseStart
                        val end: Int = if (offset > baseEnd) offset else baseEnd
                        state.updateSelection(
                            createTextAnchor(
                                sectionIndex = sectionIndex,
                                blockIndex = blockIndex,
                                blockText = text,
                                start = start,
                                end = end,
                            ),
                        )
                    }
                    change.consume()
                }
            } finally {
                onSelectingChange(false)
            }
        } else {
            val isUp: Boolean = currentEvent.changes.none { change: PointerInputChange -> change.pressed }
            val isConsumed: Boolean = currentEvent.changes.any { change: PointerInputChange -> change.isConsumed }
            if (isUp && !isConsumed && state.activeSelection != null) {
                state.clearSelection()
            }
        }
    }
}

private fun clampToLayout(position: Offset, layout: TextLayoutResult): Offset {
    val maxX: Float = (layout.size.width - 1).coerceAtLeast(0).toFloat()
    val maxY: Float = (layout.size.height - 1).coerceAtLeast(0).toFloat()
    return Offset(
        x = position.x.coerceIn(0f, maxX),
        y = position.y.coerceIn(0f, maxY),
    )
}
