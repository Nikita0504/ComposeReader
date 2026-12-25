package com.dev.composereader.compose.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TextSelection

@Composable
internal fun BlockContent(
    book: TextBook,
    bookId: Int,
    sectionIndex: Int,
    blockIndex: Int,
    block: TextBlock,
    highlights: List<TextHighlight>,
    activeSelection: TextAnchor?,
    showSelectionMenu: Boolean,
    selectionController: TextSelectionController,
    state: ReaderState,
    selectionBackgroundColor: Color,
    selectionTextColor: Color,
    selectionActions: List<SelectionAction>,
    onSelectionAction: ((SelectionAction, TextSelection) -> Unit)?,
    paragraphStyle: TextStyle,
    headingColor: Color,
    headingFontFamily: FontFamily?,
    textAlign: TextAlign,
    onLinkClick: ((String) -> Unit)?,
) {
    when (block) {
        is TextBlock.Paragraph -> SelectableBlockText(
            text = block.text,
            spans = block.spans,
            style = paragraphStyle,
            highlights = highlights,
            selection = activeSelection,
            showSelectionMenu = showSelectionMenu,
            sectionIndex = sectionIndex,
            blockIndex = blockIndex,
            state = state,
            controller = selectionController,
            selectionBackgroundColor = selectionBackgroundColor,
            selectionTextColor = selectionTextColor,
            selectionActions = selectionActions,
            onSelectionAction = onSelectionAction,
            onLinkClick = onLinkClick,
        )

        is TextBlock.Heading -> {
            val baseStyle: TextStyle = when (block.level) {
                1 -> MaterialTheme.typography.headlineMedium
                2 -> MaterialTheme.typography.headlineSmall
                3 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            }
            SelectableBlockText(
                text = block.text,
                spans = emptyList(),
                style = baseStyle.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = headingColor,
                    fontFamily = headingFontFamily ?: baseStyle.fontFamily,
                    textAlign = textAlign,
                ),
                highlights = highlights,
                selection = activeSelection,
                showSelectionMenu = showSelectionMenu,
                sectionIndex = sectionIndex,
                blockIndex = blockIndex,
                state = state,
                controller = selectionController,
                selectionBackgroundColor = selectionBackgroundColor,
                selectionTextColor = selectionTextColor,
                selectionActions = selectionActions,
                onSelectionAction = onSelectionAction,
                onLinkClick = null,
            )
        }

        is TextBlock.Image -> BookImage(book = book, bookId = bookId, ref = block.ref, alt = block.alt)
    }
}
