package com.dev.composereader.compose.selection

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.dev.composereader.compose.style.ReaderStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

public class SelectionMenuStyleTest {

    @Test
    public fun explicitMenuStyleWinsOverStyleAndFallback() {
        val style = ReaderStyle(
            backgroundColor = Color.Red,
            textColor = Color.Green,
            fontFamily = FontFamily.Serif,
            selectionMenuBackgroundColor = Color.Blue,
            selectionMenuTextColor = Color.Yellow,
            selectionMenuFontFamily = FontFamily.Monospace,
            selectionMenuFontSize = 20.sp,
        )

        val resolved = resolveSelectionMenuStyle(
            style = style,
            fallbackBackgroundColor = Color.White,
            fallbackTextColor = Color.Black,
        )

        assertEquals(Color.Blue, resolved.backgroundColor)
        assertEquals(Color.Yellow, resolved.textColor)
        assertEquals(FontFamily.Monospace, resolved.fontFamily)
        assertEquals(20.sp, resolved.fontSize)
    }

    @Test
    public fun unspecifiedMenuColorsFallBackToReaderStyleThenTheme() {
        val style = ReaderStyle(
            backgroundColor = Color(0xFFF6EEDC),
            textColor = Color(0xFF3B2F2F),
            fontFamily = FontFamily.Serif,
        )

        val resolved = resolveSelectionMenuStyle(
            style = style,
            fallbackBackgroundColor = Color.White,
            fallbackTextColor = Color.Black,
        )

        assertEquals(Color(0xFFF6EEDC), resolved.backgroundColor)
        assertEquals(Color(0xFF3B2F2F), resolved.textColor)
        assertEquals(FontFamily.Serif, resolved.fontFamily)
        assertEquals(14.sp, resolved.fontSize)
    }

    @Test
    public fun defaultStyleUsesThemeFallbacks() {
        val resolved = resolveSelectionMenuStyle(
            style = ReaderStyle(),
            fallbackBackgroundColor = Color.White,
            fallbackTextColor = Color.Black,
        )

        assertEquals(Color.White, resolved.backgroundColor)
        assertEquals(Color.Black, resolved.textColor)
        assertNull(resolved.fontFamily)
        assertEquals(14.sp, resolved.fontSize)
    }

    @Test
    public fun presetsProvideMenuColorsAndFonts() {
        for (preset in listOf(ReaderStyle.Light, ReaderStyle.Dark, ReaderStyle.Sepia)) {
            val resolved = resolveSelectionMenuStyle(
                style = preset,
                fallbackBackgroundColor = Color.White,
                fallbackTextColor = Color.Black,
            )
            assertEquals(
                preset.selectionMenuBackgroundColor.takeIf { it != Color.Unspecified }
                    ?: preset.backgroundColor,
                resolved.backgroundColor,
            )
            assertEquals(
                preset.selectionMenuTextColor.takeIf { it != Color.Unspecified }
                    ?: preset.textColor,
                resolved.textColor,
            )
        }
    }
}
