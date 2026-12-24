package com.dev.composereader.compose.registry

import com.dev.composereader.compose.render.BookRenderer
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookOpener
import com.dev.composereader.core.model.BookSource

/**
 * Explicit registry of book openers and renderers.
 */
public class ReaderRegistry(
    private val openers: List<BookOpener> = emptyList(),
    private val renderers: List<BookRenderer<*>> = emptyList(),
) {
    /**
     * Finds the first opener that can open [source].
     */
    public fun findOpener(source: BookSource): BookOpener? {
        return openers.firstOrNull { opener: BookOpener -> opener.canOpen(source) }
    }

    /**
     * Opens [source] using the first matching opener.
     */
    public suspend fun open(source: BookSource): Book {
        val opener: BookOpener = findOpener(source)
            ?: error("No opener registered for source: ${source.name ?: "unknown"}")
        return opener.open(source)
    }

    /**
     * Finds the first renderer that can render [book].
     */
    @Suppress("UNCHECKED_CAST")
    public fun <B : Book> findRenderer(book: B): BookRenderer<B>? {
        return renderers.firstOrNull { renderer: BookRenderer<*> -> renderer.supports(book) } as BookRenderer<B>?
    }
}
