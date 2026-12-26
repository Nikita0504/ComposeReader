package com.dev.composereader.compose.style

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Visual styling for text rendering.
 *
 * Color values set to [Color.Unspecified] fall back to the current theme/default.
 *
 * @property fontSize Base paragraph font size.
 * @property lineHeight Base paragraph line height.
 * @property fontFamily Paragraph font family, or `null` to use the default.
 * @property fontWeight Paragraph font weight, or `null` to use the default.
 * @property textAlign Paragraph text alignment.
 * @property horizontalPadding Horizontal content padding.
 * @property verticalPadding Vertical content padding.
 * @property paragraphSpacing Vertical spacing between section blocks/items.
 * @property textColor Text color; [Color.Unspecified] uses theme default.
 * @property backgroundColor Background color; [Color.Unspecified] uses theme default.
 * @property selectionBackgroundColor Background of the active text selection;
 * [Color.Unspecified] uses the theme primary color with reduced alpha.
 * @property selectionTextColor Text color of the active text selection;
 * [Color.Unspecified] leaves the block text color unchanged.
 * @property selectionMenuBackgroundColor Background of the text selection menu;
 * [Color.Unspecified] falls back to [backgroundColor] and then the theme surface.
 * @property selectionMenuTextColor Text color of the text selection menu;
 * [Color.Unspecified] falls back to [textColor] and then the theme content color.
 * @property selectionMenuFontFamily Font family of the text selection menu;
 * `null` falls back to [fontFamily].
 * @property selectionMenuFontSize Font size of the text selection menu.
 */
@Immutable
public data class ReaderStyle(
    val fontSize: TextUnit = 18.sp,
    val lineHeight: TextUnit = 28.sp,
    val fontFamily: FontFamily? = null,
    val fontWeight: FontWeight? = null,
    val textAlign: TextAlign = TextAlign.Start,
    val horizontalPadding: Dp = 16.dp,
    val verticalPadding: Dp = 16.dp,
    val paragraphSpacing: Dp = 12.dp,
    val textColor: Color = Color.Unspecified,
    val backgroundColor: Color = Color.Unspecified,
    val selectionBackgroundColor: Color = Color.Unspecified,
    val selectionTextColor: Color = Color.Unspecified,
    val selectionMenuBackgroundColor: Color = Color.Unspecified,
    val selectionMenuTextColor: Color = Color.Unspecified,
    val selectionMenuFontFamily: FontFamily? = null,
    val selectionMenuFontSize: TextUnit = 14.sp,
) {
    public companion object {
        /** Light reading theme. */
        public val Light: ReaderStyle = ReaderStyle(
            textColor = Color(0xFF1A1A1A),
            backgroundColor = Color(0xFFFFFFFF),
            selectionMenuBackgroundColor = Color(0xFFFFFFFF),
            selectionMenuTextColor = Color(0xFF1A1A1A),
        )

        /** Dark reading theme. */
        public val Dark: ReaderStyle = ReaderStyle(
            textColor = Color(0xFFE6E1D8),
            backgroundColor = Color(0xFF121212),
            selectionMenuBackgroundColor = Color(0xFF1E1E1E),
            selectionMenuTextColor = Color(0xFFE6E1D8),
        )

        /** Sepia reading theme. */
        public val Sepia: ReaderStyle = ReaderStyle(
            textColor = Color(0xFF3B2F2F),
            backgroundColor = Color(0xFFF6EEDC),
            selectionMenuBackgroundColor = Color(0xFFF6EEDC),
            selectionMenuTextColor = Color(0xFF3B2F2F),
        )
    }
}
