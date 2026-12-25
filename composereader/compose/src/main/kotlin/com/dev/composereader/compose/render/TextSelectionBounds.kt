package com.dev.composereader.compose.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntRect
import com.dev.composereader.core.model.TextAnchor
import kotlin.math.roundToInt

internal fun selectionBoundsInWindow(
    anchor: TextAnchor,
    text: String,
    layout: TextLayoutResult,
    coordinates: LayoutCoordinates,
): IntRect? {
    val start: Int = anchor.start.coerceIn(0, text.length)
    val end: Int = anchor.end.coerceIn(start, text.length)
    if (end <= start || start > text.lastIndex) return null

    val firstBox = layout.getBoundingBox(start)
    val lastBox = layout.getBoundingBox(end - 1)
    val left: Float = minOf(firstBox.left, lastBox.left)
    val top: Float = minOf(firstBox.top, lastBox.top)
    val right: Float = maxOf(firstBox.right, lastBox.right)
    val bottom: Float = maxOf(firstBox.bottom, lastBox.bottom)
    val origin: Offset = coordinates.localToWindow(Offset.Zero)

    return IntRect(
        left = (left + origin.x).roundToInt(),
        top = (top + origin.y).roundToInt(),
        right = (right + origin.x).roundToInt(),
        bottom = (bottom + origin.y).roundToInt(),
    )
}
