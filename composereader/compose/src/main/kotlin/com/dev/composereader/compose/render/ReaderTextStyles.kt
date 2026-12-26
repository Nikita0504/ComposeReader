package com.dev.composereader.compose.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.dev.composereader.compose.selection.SelectionMenuStyle
import com.dev.composereader.compose.selection.resolveSelectionMenuStyle
import com.dev.composereader.compose.style.ReaderStyle

internal data class ReaderTextStyles(
    val paragraph: TextStyle,
    val headings: List<TextStyle>,
    val selection: Color,
    val menu: SelectionMenuStyle,
)

@Composable
internal fun ReaderStyle.resolveTextStyles(): ReaderTextStyles {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val body = typography.bodyLarge
    val foreground = textColor.takeIf { it != Color.Unspecified } ?: colors.onBackground
    return ReaderTextStyles(
        paragraph = body.copy(
            fontSize = fontSize,
            lineHeight = lineHeight,
            color = foreground,
            fontFamily = fontFamily ?: body.fontFamily,
            fontWeight = fontWeight ?: body.fontWeight,
            textAlign = textAlign,
        ),
        headings = listOf(
            typography.headlineMedium,
            typography.headlineSmall,
            typography.titleLarge,
            typography.titleMedium,
        ).map { heading ->
            heading.copy(
                fontWeight = FontWeight.SemiBold,
                color = foreground,
                fontFamily = fontFamily ?: heading.fontFamily,
                textAlign = textAlign,
            )
        },
        selection = selectionBackgroundColor.takeIf { it != Color.Unspecified }
            ?: colors.primary.copy(alpha = 0.28f),
        menu = resolveSelectionMenuStyle(this, colors.surface, colors.onSurface),
    )
}
