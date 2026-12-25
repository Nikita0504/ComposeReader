package com.dev.composereader.core.model

/**
 * Random-access byte reader over a book source.
 */
public interface SeekableSource : AutoCloseable {
    /** Total content size in bytes. */
    public val size: Long

    /**
     * Reads up to [length] bytes starting at [offset].
     *
     * Returns an empty array when [offset] is at or beyond the end of the source.
     */
    public fun read(offset: Long, length: Int): ByteArray
}
