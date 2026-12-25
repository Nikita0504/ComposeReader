package com.dev.composereader.compose.render

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.dev.composereader.core.model.TextAnchor

/**
 * A highlight painted over the text range addressed by [anchor].
 *
 * The library only renders highlights supplied by the application; it does not
 * store or interpret annotation types, colors, notes, or tags. The application
 * maps its own annotation model to a list of [TextHighlight] values.
 *
 * @property anchor Model-space range to highlight. Ranges outside the rendered
 * block text are clamped; anchors for non-text blocks are ignored.
 * @property backgroundColor Highlight background; [Color.Unspecified] leaves
 * the existing background untouched.
 * @property textColor Optional highlight text color; [Color.Unspecified] keeps
 * the block text color. Link colors keep precedence over this color.
 * @property underline Whether to underline the highlighted range.
 */
@Immutable
public data class TextHighlight(
    val anchor: TextAnchor,
    val backgroundColor: Color = Color.Unspecified,
    val textColor: Color = Color.Unspecified,
    val underline: Boolean = false,
)
