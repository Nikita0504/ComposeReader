package com.dev.composereader.compose.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.dev.composereader.core.model.TextSelection

@Composable
internal fun SelectionHandlesOverlay(
    selection: TextSelection?,
    controller: TextSelectionController,
    handleColor: Color,
    listState: LazyListState,
) {
    // Reading scroll position makes handles follow the selected text while scrolling.
    val scrollStamp: Pair<Int, Int> = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
    var coordinates: LayoutCoordinates? by remember { mutableStateOf(null) }
    val density = LocalDensity.current
    val knobOffsetPx: Float = with(density) { HANDLE_KNOB_OFFSET_DP.dp.toPx() }
    val handles: SelectionHandles? = remember(selection, controller, knobOffsetPx, scrollStamp) {
        selection?.let { currentSelection: TextSelection ->
            controller.selectionHandles(selection = currentSelection, knobOffsetPx = knobOffsetPx)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { layoutCoordinates: LayoutCoordinates ->
                coordinates = layoutCoordinates
            },
    ) {
        val origin: Offset? = coordinates?.localToWindow(Offset.Zero)
        if (handles != null && origin != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val knobRadiusPx: Float = 6.dp.toPx()
                val stemWidthPx: Float = 2.dp.toPx()
                handles.start?.let { point: SelectionHandlePoint ->
                    val anchor: Offset = point.anchor - origin
                    val knob: Offset = point.knobCenter - origin
                    drawLine(
                        color = handleColor,
                        start = anchor,
                        end = knob,
                        strokeWidth = stemWidthPx,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(color = handleColor, radius = knobRadiusPx, center = knob)
                }
                handles.end?.let { point: SelectionHandlePoint ->
                    val anchor: Offset = point.anchor - origin
                    val knob: Offset = point.knobCenter - origin
                    drawLine(
                        color = handleColor,
                        start = anchor,
                        end = knob,
                        strokeWidth = stemWidthPx,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(color = handleColor, radius = knobRadiusPx, center = knob)
                }
            }
        }
    }
}
