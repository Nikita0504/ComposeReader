package com.dev.composereader.compose.render

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.core.model.TextSelection
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal fun Modifier.textSelectionGestures(
    key: BlockKey,
    text: String,
    state: ReaderState,
    controller: TextSelectionController,
    getLayout: () -> TextLayoutResult?,
    getCoordinates: () -> LayoutCoordinates?,
    onSelectingChange: (Boolean) -> Unit,
): Modifier = pointerInput(key, text, state, controller) {
    val edgeThresholdPx: Float = 48.dp.toPx()
    val scrollStepPx: Float = 24.dp.toPx()
    coroutineScope {
        awaitEachGesture {
            val down: PointerInputChange = awaitFirstDown(requireUnconsumed = false)
            val longPress: PointerInputChange? = awaitLongPressOrCancellation(down.id)
            if (longPress != null) {
                val layout: TextLayoutResult = getLayout() ?: return@awaitEachGesture
                val initialCoordinates: LayoutCoordinates = getCoordinates() ?: return@awaitEachGesture
                val gesture: SelectionGesture = controller.startSelection(
                    key = key,
                    text = text,
                    layout = layout,
                    localPosition = longPress.position,
                ) ?: return@awaitEachGesture

                controller.isSelecting = true
                onSelectingChange(true)
                state.updateSelection(gesture.initialSelection)
                longPress.consume()
                var lastWindowPosition: Offset = initialCoordinates.localToWindow(longPress.position)
                try {
                    val autoScrollJob = launch {
                        while (isActive) {
                            val bounds = controller.viewportBoundsInWindow()
                            if (bounds != null) {
                                val delta: Float = when {
                                    lastWindowPosition.y < bounds.top + edgeThresholdPx -> -scrollStepPx
                                    lastWindowPosition.y > bounds.bottom - edgeThresholdPx -> scrollStepPx
                                    else -> 0f
                                }
                                if (delta != 0f) {
                                    state.listState.scrollBy(delta)
                                    controller.selectionAt(gesture, lastWindowPosition)?.let { selection ->
                                        state.updateSelection(selection)
                                    }
                                }
                            }
                            delay(16L)
                        }
                    }
                    try {
                        drag(longPress.id) { change: PointerInputChange ->
                            val windowPosition: Offset? = getCoordinates()?.localToWindow(change.position)
                            if (windowPosition != null) {
                                lastWindowPosition = windowPosition
                                val selection: TextSelection? = controller.selectionAt(gesture, windowPosition)
                                if (selection != null) state.updateSelection(selection)
                            }
                            change.consume()
                        }
                    } finally {
                        autoScrollJob.cancel()
                    }
                } finally {
                    controller.isSelecting = false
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
}
