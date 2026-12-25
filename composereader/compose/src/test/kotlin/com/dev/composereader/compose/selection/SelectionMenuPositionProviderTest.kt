package com.dev.composereader.compose.selection

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

public class SelectionMenuPositionProviderTest {

    @Test
    public fun `menu is centered above selection when there is room`() {
        val provider = SelectionMenuPositionProvider(
            selectionBounds = IntRect(left = 100, top = 200, right = 200, bottom = 230),
            gapPx = 8,
        )

        val position = provider.calculatePosition(
            anchorBounds = IntRect.Zero,
            windowSize = IntSize(width = 500, height = 800),
            layoutDirection = LayoutDirection.Ltr,
            popupContentSize = IntSize(width = 120, height = 40),
        )

        assertEquals(IntOffset(x = 90, y = 152), position)
    }

    @Test
    public fun `menu is placed below selection when there is no room above`() {
        val provider = SelectionMenuPositionProvider(
            selectionBounds = IntRect(left = 100, top = 20, right = 200, bottom = 50),
            gapPx = 8,
        )

        val position = provider.calculatePosition(
            anchorBounds = IntRect.Zero,
            windowSize = IntSize(width = 500, height = 800),
            layoutDirection = LayoutDirection.Ltr,
            popupContentSize = IntSize(width = 120, height = 40),
        )

        assertEquals(IntOffset(x = 90, y = 58), position)
    }

    @Test
    public fun `menu horizontal position is clamped to window`() {
        val provider = SelectionMenuPositionProvider(
            selectionBounds = IntRect(left = 0, top = 300, right = 20, bottom = 330),
            gapPx = 8,
        )

        val leftPosition = provider.calculatePosition(
            anchorBounds = IntRect.Zero,
            windowSize = IntSize(width = 500, height = 800),
            layoutDirection = LayoutDirection.Ltr,
            popupContentSize = IntSize(width = 120, height = 40),
        )
        val rightProvider = SelectionMenuPositionProvider(
            selectionBounds = IntRect(left = 480, top = 300, right = 500, bottom = 330),
            gapPx = 8,
        )
        val rightPosition = rightProvider.calculatePosition(
            anchorBounds = IntRect.Zero,
            windowSize = IntSize(width = 500, height = 800),
            layoutDirection = LayoutDirection.Ltr,
            popupContentSize = IntSize(width = 120, height = 40),
        )

        assertEquals(0, leftPosition.x)
        assertEquals(380, rightPosition.x)
        assertEquals(leftPosition.y, rightPosition.y)
    }
}
