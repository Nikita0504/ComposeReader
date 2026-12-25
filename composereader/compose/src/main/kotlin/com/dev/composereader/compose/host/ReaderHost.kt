package com.dev.composereader.compose.host

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.BookRenderer
import com.dev.composereader.compose.render.TextHighlight
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextSelection

/**
 * Creates and remembers a [ReaderState] across recompositions and configuration changes.
 */
@Composable
public fun rememberReaderState(
    initialLocator: Locator = Locator(),
): ReaderState {
    return rememberSaveable(saver = ReaderState.Saver) {
        ReaderState(initialLocator)
    }
}

/**
 * Hosts a renderer selected from [registry] for [book].
 *
 * @param highlights Application-owned highlights to paint over text ranges.
 * @param selectionActions Application-defined actions for the text selection menu.
 * @param onSelectionChange Called with the current [ReaderState.activeSelection]
 * when composition starts and whenever it changes, including reset to `null`.
 * @param onSelectionAction Called when the user triggers one of [selectionActions].
 */
@Composable
public fun ReaderHost(
    book: Book,
    registry: ReaderRegistry,
    modifier: Modifier = Modifier,
    state: ReaderState = rememberReaderState(),
    style: ReaderStyle = ReaderStyle(),
    highlights: List<TextHighlight> = emptyList(),
    selectionActions: List<SelectionAction> = emptyList(),
    onSelectionChange: ((TextSelection?) -> Unit)? = null,
    onSelectionAction: ((SelectionAction, TextSelection) -> Unit)? = null,
) {
    val renderer: BookRenderer<Book>? = remember(book, registry) { registry.findRenderer(book) }

    DisposableEffect(book, state) {
        state.bindBook(book.sectionCount)
        onDispose { state.unbindBook() }
    }

    val latestOnSelectionChange = rememberUpdatedState(onSelectionChange)
    LaunchedEffect(state) {
        snapshotFlow { state.activeSelection }.collect { selection: TextSelection? ->
            latestOnSelectionChange.value?.invoke(selection)
        }
    }

    if (renderer == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No renderer for book: ${book::class.simpleName}",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    @Suppress("UNCHECKED_CAST")
    renderer.Render(
        book = book,
        state = state,
        style = style,
        modifier = modifier,
        highlights = highlights,
        selectionActions = selectionActions,
        onSelectionAction = onSelectionAction,
    )
}
