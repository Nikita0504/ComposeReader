package com.dev.composereader.core.model

/**
 * A [BookSource] that can open a random-access reader over its content.
 */
public interface SeekableBookSource : BookSource {
    /** Total content size in bytes. */
    public val size: Long

    /** Opens a fresh seekable reader; callers must close it after use. */
    public fun openSeekable(): SeekableSource
}
