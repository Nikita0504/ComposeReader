package com.dev.composereader.core.model

/**
 * Shared text book backed by indexed sections.
 *
 * [sectionLoader] is called only by [loadSection], so opening a book does not require
 * loading all its blocks into memory.
 */
public class TextBook(
    override val metadata: BookMetadata,
    override val toc: List<TocEntry>,
    override val sectionCount: Int,
    private val sectionLoader: suspend (Int) -> List<TextBlock>,
    private val resourceLoader: suspend (String) -> ByteArray? = { null },
    private val onClose: () -> Unit = {},
) : Book {

    init {
        require(sectionCount >= 0) { "sectionCount must be non-negative" }
    }

    override suspend fun loadSection(index: Int): List<TextBlock> {
        require(index in 0 until sectionCount) { "Section index out of bounds: $index" }
        return sectionLoader(index)
    }

    override suspend fun loadResource(ref: String): ByteArray? = resourceLoader(ref)

    override fun close() {
        onClose()
    }
}
