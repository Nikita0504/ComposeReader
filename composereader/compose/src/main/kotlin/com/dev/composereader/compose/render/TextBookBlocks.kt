package com.dev.composereader.compose.render

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
    selectionTextColor: Color,
    selectionActions: List<SelectionAction>,
    onSelectionAction: ((SelectionAction, TextSelection) -> Unit)?,
    styles: ReaderTextStyles,
    onLinkClick: ((String) -> Unit)?,
) {
    when (block) {
        is TextBlock.Paragraph -> SelectableBlockText(
            text = block.text,
            spans = block.spans,
            style = styles.paragraph,
            highlights = highlights,
            selection = activeSelection,
            showSelectionMenu = showSelectionMenu,
            sectionIndex = sectionIndex,
            blockIndex = blockIndex,
            state = state,
            controller = selectionController,
            selectionBackgroundColor = styles.selection,
            selectionTextColor = selectionTextColor,
            selectionActions = selectionActions,
            menuStyle = styles.menu,
            onSelectionAction = onSelectionAction,
            onLinkClick = onLinkClick,
        )

        is TextBlock.Heading -> {
            SelectableBlockText(
                text = block.text,
                spans = emptyList(),
                style = styles.headings[(block.level - 1).coerceIn(styles.headings.indices)],
                highlights = highlights,
                selection = activeSelection,
                showSelectionMenu = showSelectionMenu,
                sectionIndex = sectionIndex,
                blockIndex = blockIndex,
                state = state,
                controller = selectionController,
                selectionBackgroundColor = styles.selection,
                selectionTextColor = selectionTextColor,
                selectionActions = selectionActions,
                menuStyle = styles.menu,
                onSelectionAction = onSelectionAction,
                onLinkClick = null,
            )
        }

        is TextBlock.Image -> BookImage(book = book, bookId = bookId, ref = block.ref, alt = block.alt)
    }
}
