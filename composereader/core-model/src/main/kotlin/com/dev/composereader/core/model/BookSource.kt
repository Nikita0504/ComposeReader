package com.dev.composereader.core.model

import okio.Buffer
import okio.FileSystem
import okio.Path
import okio.Source

/**
 * Source of book content.
 *
 * Implementations should provide a fresh [open] stream on each call when possible.
 * Sources that support random access should also implement [SeekableBookSource] so
 * readers can jump to sections without buffering the whole book in memory.
 *
 * The interface is intentionally not sealed so platform-specific sources, such as
 * an Android `Uri` source, can be implemented outside this module.
 */
public interface BookSource {
    /** Human-readable source name, usually a file name. */
    public val name: String?

    /** Opens a fresh sequential source for reading the content. */
    public fun open(): Source

    /**
     * [BookSource] backed by a local file.
     */
    public data class FileSource(
        public val file: Path,
    ) : SeekableBookSource {
        override val name: String = file.name

        override val size: Long
            get() = FileSystem.SYSTEM.metadataOrNull(file)?.size ?: 0L

        override fun open(): Source = FileSystem.SYSTEM.source(file)

        override fun openSeekable(): SeekableSource = FileSeekableSource(file)
    }

    /**
     * [BookSource] backed by in-memory bytes.
     */
    public data class BytesSource(
        public val bytes: ByteArray,
        override val name: String? = null,
    ) : SeekableBookSource {
        override val size: Long
            get() = bytes.size.toLong()

        override fun open(): Source = Buffer().write(bytes)

        override fun openSeekable(): SeekableSource = BytesSeekableSource(bytes)
    }
}
