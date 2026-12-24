package com.dev.composereader.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
     * Renders [book] using [state] and [style].
     */
    @Composable
    public fun Render(
        book: B,
        state: ReaderState,
        style: ReaderStyle,
        modifier: Modifier = Modifier,
    )
}
