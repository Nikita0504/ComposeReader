package com.dev.composereader.compose.style

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Visual styling for text rendering.
 *
 * @property fontSize Base paragraph font size.
 * @property lineHeight Base paragraph line height.
 * @property textColor Text color; [Color.Unspecified] uses theme default.
 * @property backgroundColor Background color; [Color.Unspecified] uses theme default.
 */
@Immutable
public data class ReaderStyle(
    val fontSize: TextUnit = 18.sp,
    val lineHeight: TextUnit = 28.sp,
    val textColor: Color = Color.Unspecified,
    val backgroundColor: Color = Color.Unspecified,
)
