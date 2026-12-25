package com.dev.composereader.compose.render

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.TextSelection

/**
 * Renders a supported [Book] type.
 */
public interface BookRenderer<B : Book> {
    /**
     * Returns `true` when this renderer can render [book].
     */
    public fun supports(book: Book): Boolean

    /**
     * Renders [book] using [state], [style], and application-supplied text
     * interaction configuration.
     *
     * @param highlights Highlights to draw over text ranges; renderers that do not
     * support text highlights may ignore this parameter.
     * @param selectionActions Actions shown in the text selection menu. An empty
     * list hides the menu while keeping selection state active.
     * @param onSelectionAction Called when the user triggers one of
     * [selectionActions] for the active [TextSelection].
     */
    @Composable
    public fun Render(
        book: B,
        state: ReaderState,
        style: ReaderStyle,
        modifier: Modifier = Modifier,
        highlights: List<TextHighlight> = emptyList(),
        selectionActions: List<SelectionAction> = emptyList(),
        onSelectionAction: ((SelectionAction, TextSelection) -> Unit)? = null,
    )
}
