package com.dev.composereader.compose.selection

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import com.dev.composereader.compose.style.ReaderStyle

internal data class SelectionMenuStyle(
    val backgroundColor: Color,
    val textColor: Color,
    val fontFamily: FontFamily?,
    val fontSize: TextUnit,
)

internal fun resolveSelectionMenuStyle(
    style: ReaderStyle,
    fallbackBackgroundColor: Color,
    fallbackTextColor: Color,
): SelectionMenuStyle = SelectionMenuStyle(
    backgroundColor = style.selectionMenuBackgroundColor
        .takeIf { it != Color.Unspecified }
        ?: style.backgroundColor.takeIf { it != Color.Unspecified }
        ?: fallbackBackgroundColor,
    textColor = style.selectionMenuTextColor
        .takeIf { it != Color.Unspecified }
        ?: style.textColor.takeIf { it != Color.Unspecified }
        ?: fallbackTextColor,
    fontFamily = style.selectionMenuFontFamily ?: style.fontFamily,
    fontSize = style.selectionMenuFontSize,
)
