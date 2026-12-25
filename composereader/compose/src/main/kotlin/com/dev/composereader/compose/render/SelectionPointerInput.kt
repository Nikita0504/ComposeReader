package com.dev.composereader.compose.render

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.dp
import com.dev.composereader.compose.selection.contains
import com.dev.composereader.compose.selection.endPosition
import com.dev.composereader.compose.selection.startPosition
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.core.model.TextSelection
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val HANDLE_KNOB_OFFSET_DP: Float = 22f
internal const val HANDLE_TOUCH_RADIUS_DP: Float = 28f

private enum class HandleKind {
    Start,
    End,
}

internal fun Modifier.textBookSelectionGestures(
    state: ReaderState,
    controller: TextSelectionController,
    getRootCoordinates: () -> LayoutCoordinates?,
    onSelectingChange: (Boolean) -> Unit,
): Modifier = pointerInput(state, controller) {
    val knobOffsetPx: Float = HANDLE_KNOB_OFFSET_DP.dp.toPx()
    val touchRadiusPx: Float = HANDLE_TOUCH_RADIUS_DP.dp.toPx()
    val edgeThresholdPx: Float = 48.dp.toPx()
    val scrollStepPx: Float = 24.dp.toPx()
    val touchSlop: Float = viewConfiguration.touchSlop
    coroutineScope {
        awaitEachGesture {
            val down: PointerInputChange = awaitFirstDown(requireUnconsumed = false)
            val downRoot: LayoutCoordinates = getRootCoordinates() ?: return@awaitEachGesture
            val downWindow: Offset = downRoot.localToWindow(down.position)
            val activeSelection: TextSelection? = state.activeSelection
            val handle: HandleHit? = hitHandle(
                selection = activeSelection,
                controller = controller,
                knobOffsetPx = knobOffsetPx,
                touchRadiusPx = touchRadiusPx,
                windowPosition = downWindow,
            )

            if (handle != null && activeSelection != null) {
                down.consume()
                onSelectingChange(true)
                try {
                    var lastWindowPosition: Offset = downWindow
                    val fixedEnd = if (handle.kind == HandleKind.Start) activeSelection.endPosition() else null
                    val fixedStart = if (handle.kind == HandleKind.End) activeSelection.startPosition() else null
                    val verticalAdjustment: Float = if (handle.point.knobCenter.y >= handle.point.anchor.y) {
                        -knobOffsetPx
                    } else {
                        knobOffsetPx
                    }
                    fun updateAt(windowPosition: Offset) {
                        val adjustedPosition = Offset(
                            x = windowPosition.x,
                            y = windowPosition.y + verticalAdjustment,
                        )
                        val target = controller.nearestPosition(adjustedPosition) ?: return
                        val updated: TextSelection? = when (handle.kind) {
                            HandleKind.Start -> {
                                val end = fixedEnd ?: return
                                if (target >= end) return
                                controller.selectionBetween(target, end)
                            }

                            HandleKind.End -> {
                                val start = fixedStart ?: return
                                if (target <= start) return
                                controller.selectionBetween(start, target)
                            }
                        }
                        if (updated != null) state.updateSelection(updated)
                    }
                    val autoScrollJob = launch {
                        autoScroll(
                            state = state,
                            controller = controller,
                            getWindowPosition = { lastWindowPosition },
                            edgeThresholdPx = edgeThresholdPx,
                            scrollStepPx = scrollStepPx,
                            onScrolled = { updateAt(lastWindowPosition) },
                        )
                    }
                    try {
                        dragSelectionPointer(down.id) { change: PointerInputChange ->
                            val root: LayoutCoordinates? = getRootCoordinates()
                            if (root != null) {
                                lastWindowPosition = root.localToWindow(change.position)
                                updateAt(lastWindowPosition)
                            }
                        }
                    } finally {
                        autoScrollJob.cancel()
                    }
                } finally {
                    onSelectingChange(false)
                }
                return@awaitEachGesture
            }

            val longPress: PointerInputChange? = awaitLongPressOrCancellation(down.id)
            if (longPress != null) {
                val root: LayoutCoordinates = getRootCoordinates() ?: return@awaitEachGesture
                val windowPosition: Offset = root.localToWindow(longPress.position)
                val gesture: SelectionGesture = controller.startSelectionAt(windowPosition)
                    ?: return@awaitEachGesture
                onSelectingChange(true)
                state.updateSelection(gesture.initialSelection)
                longPress.consume()
                try {
                    var lastWindowPosition: Offset = windowPosition
                    val autoScrollJob = launch {
                        autoScroll(
                            state = state,
                            controller = controller,
                            getWindowPosition = { lastWindowPosition },
                            edgeThresholdPx = edgeThresholdPx,
                            scrollStepPx = scrollStepPx,
                            onScrolled = {
                                controller.selectionAt(gesture, lastWindowPosition)?.let { selection ->
                                    state.updateSelection(selection)
                                }
                            },
                        )
                    }
                    try {
                        dragSelectionPointer(longPress.id) { change: PointerInputChange ->
                            val currentRoot: LayoutCoordinates? = getRootCoordinates()
                            if (currentRoot != null) {
                                lastWindowPosition = currentRoot.localToWindow(change.position)
                                controller.selectionAt(gesture, lastWindowPosition)?.let { selection ->
                                    state.updateSelection(selection)
                                }
                            }
                        }
                    } finally {
                        autoScrollJob.cancel()
                    }
                } finally {
                    onSelectingChange(false)
                }
            } else {
                val isUp: Boolean = currentEvent.changes.none { change: PointerInputChange -> change.pressed }
                val isConsumed: Boolean = currentEvent.changes.any { change: PointerInputChange -> change.isConsumed }
                val upChange: PointerInputChange? = currentEvent.changes.firstOrNull { change: PointerInputChange ->
                    change.id == down.id
                }
                if (isUp && !isConsumed && upChange != null) {
                    val moved: Float = (upChange.position - down.position).getDistance()
                    if (moved <= touchSlop) {
                        val selection: TextSelection? = state.activeSelection
                        val root: LayoutCoordinates? = getRootCoordinates()
                        val tapWindow: Offset? = root?.localToWindow(upChange.position)
                        if (selection != null && tapWindow != null) {
                            val position = controller.hitTestPosition(tapWindow)
                            if (position != null && selection.contains(position)) {
                                state.clearSelection()
                            }
                        }
                    }
                }
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.dragSelectionPointer(
    pointerId: PointerId,
    onMove: (PointerInputChange) -> Unit,
) {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change: PointerInputChange = event.changes.firstOrNull { candidate: PointerInputChange ->
            candidate.id == pointerId
        } ?: break
        if (!change.pressed) break
        onMove(change)
        change.consume()
    }
}

private data class HandleHit(
    val kind: HandleKind,
    val point: SelectionHandlePoint,
)

private fun hitHandle(
    selection: TextSelection?,
    controller: TextSelectionController,
    knobOffsetPx: Float,
    touchRadiusPx: Float,
    windowPosition: Offset,
): HandleHit? {
    if (selection == null) return null
    val handles: SelectionHandles = controller.selectionHandles(selection, knobOffsetPx)
    val startPoint: SelectionHandlePoint? = handles.start?.takeIf { point: SelectionHandlePoint ->
        (point.knobCenter - windowPosition).getDistance() <= touchRadiusPx
    }
    val endPoint: SelectionHandlePoint? = handles.end?.takeIf { point: SelectionHandlePoint ->
        (point.knobCenter - windowPosition).getDistance() <= touchRadiusPx
    }
    val startDistance: Float? = startPoint?.let { point ->
        (point.knobCenter - windowPosition).getDistance()
    }
    val endDistance: Float? = endPoint?.let { point ->
        (point.knobCenter - windowPosition).getDistance()
    }
    return when {
        startPoint != null && (endPoint == null || (startDistance ?: Float.MAX_VALUE) <= (endDistance ?: Float.MAX_VALUE)) ->
            HandleHit(kind = HandleKind.Start, point = startPoint)

        endPoint != null -> HandleHit(kind = HandleKind.End, point = endPoint)
        else -> null
    }
}

private suspend fun autoScroll(
    state: ReaderState,
    controller: TextSelectionController,
    getWindowPosition: () -> Offset,
    edgeThresholdPx: Float,
    scrollStepPx: Float,
    onScrolled: () -> Unit,
) {
    while (true) {
        val bounds = controller.viewportBoundsInWindow()
        val windowPosition: Offset = getWindowPosition()
        if (bounds != null) {
            val delta: Float = when {
                windowPosition.y < bounds.top + edgeThresholdPx -> -scrollStepPx
                windowPosition.y > bounds.bottom - edgeThresholdPx -> scrollStepPx
                else -> 0f
            }
            if (delta != 0f) {
                state.listState.scrollBy(delta)
                onScrolled()
            }
        }
        delay(16L)
    }
}
