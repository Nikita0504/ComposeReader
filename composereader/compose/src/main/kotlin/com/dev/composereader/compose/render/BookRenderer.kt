package com.dev.composereader.compose.render

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.Book

/**
 * Renders a supported [Book] type.
 */
public interface BookRenderer<B : Book> {
    /**
     * Returns `true` when this renderer can render [book].
     */
    public fun supports(book: Book): Boolean

    /**
     * Renders [book] using [state], [style], and application-supplied [highlights].
     *
     * @param highlights Highlights to draw over text ranges; renderers that do not
     * support text highlights may ignore this parameter.
     */
    @Composable
    public fun Render(
        book: B,
        state: ReaderState,
        style: ReaderStyle,
        modifier: Modifier = Modifier,
        highlights: List<TextHighlight> = emptyList(),
    )
}
