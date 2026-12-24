package com.dev.composereader.core.model

/**
 * An opened book that can load content by section index.
 */
public interface Book : AutoCloseable {
    /** Metadata extracted from the source. */
    public val metadata: BookMetadata

    /** Table of contents entries. */
    public val toc: List<TocEntry>

    /** Number of loadable sections. */
    public val sectionCount: Int

    /**
     * Loads blocks of one section by index.
     *
     * Implementations decide whether a section is a chapter, a byte range, or another
     * format-specific unit. The index is stable for the lifetime of the book.
     */
    public suspend fun loadSection(index: Int): List<TextBlock>

    /**
     * Loads a binary resource referenced by [ref], such as an embedded image.
     *
     * Returns `null` when the resource is missing or cannot be decoded.
     */
    public suspend fun loadResource(ref: String): ByteArray? = null

    /** Releases resources held by the book. */
    override fun close()
}
