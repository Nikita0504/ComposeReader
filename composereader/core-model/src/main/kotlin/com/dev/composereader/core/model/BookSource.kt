package com.dev.composereader.core.model

import java.io.File
import java.io.InputStream

/**
 * Source of book content.
 *
 * Implementations should provide a fresh [open] stream on each call when possible.
 *
 * The interface is intentionally not sealed so platform-specific sources, such as
 * an Android `Uri` source, can be implemented outside this module.
 */
public interface BookSource {
    /** Human-readable source name, usually a file name. */
    public val name: String?

    /** Opens a fresh input stream for reading the source. */
    public fun open(): InputStream

    /**
     * [BookSource] backed by a local file.
     */
    public data class FileSource(
        val file: File,
    ) : BookSource {
        override val name: String = file.name

        override fun open(): InputStream = file.inputStream()
    }

    /**
     * [BookSource] backed by in-memory bytes.
     */
    public data class BytesSource(
        val bytes: ByteArray,
        override val name: String? = null,
    ) : BookSource {
        override fun open(): InputStream = bytes.inputStream()
    }
}
