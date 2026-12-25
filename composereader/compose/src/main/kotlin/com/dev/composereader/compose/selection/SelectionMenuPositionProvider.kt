package com.dev.composereader.compose.selection

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider

internal class SelectionMenuPositionProvider(
    private val selectionBounds: IntRect,
    private val gapPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX: Int = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val maxY: Int = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        val centeredX: Int = selectionBounds.left + selectionBounds.width / 2 - popupContentSize.width / 2
        val x: Int = centeredX.coerceIn(0, maxX)
        val above: Int = selectionBounds.top - popupContentSize.height - gapPx
        val y: Int = if (above >= 0) {
            above
        } else {
            (selectionBounds.bottom + gapPx).coerceIn(0, maxY)
        }
        return IntOffset(x = x, y = y)
    }
}
