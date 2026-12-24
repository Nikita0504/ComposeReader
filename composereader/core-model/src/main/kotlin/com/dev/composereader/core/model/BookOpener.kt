package com.dev.composereader.core.model

/**
 * Parses a [BookSource] into a [Book].
 */
public interface BookOpener {
    /**
     * Returns `true` when this opener can handle [source].
     */
    public fun canOpen(source: BookSource): Boolean

    /**
     * Opens [source] and returns a ready-to-read [Book].
     */
    public suspend fun open(source: BookSource): Book
}
