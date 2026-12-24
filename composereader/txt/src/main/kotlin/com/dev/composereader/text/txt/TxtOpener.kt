package com.dev.composereader.text.txt

import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.BookOpener
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TocEntry
import java.nio.charset.Charset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Opens plain text files as section-indexed [TextBook] instances.
 *
 * The opener builds a cheap byte-offset index once and reads section content on demand.
 * Section boundaries are placed on newline bytes, so UTF-8 and single-byte encodings such
 * as windows-1251 are safe. UTF-16 is not supported.
 */
public class TxtOpener(
    private val charset: Charset = Charsets.UTF_8,
    private val sectionSizeBytes: Int = DEFAULT_SECTION_SIZE,
) : BookOpener {

    override fun canOpen(source: BookSource): Boolean {
        return source.name?.endsWith(".txt", ignoreCase = true) == true
    }

    override suspend fun open(source: BookSource): Book = withContext(Dispatchers.IO) {
        val txtSource: TxtSource = source.toTxtSource()
        val sections: List<TxtSection> = TxtSectionIndexer.build(txtSource, sectionSizeBytes, charset)
        val title: String? = source.name
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }

        TextBook(
            metadata = BookMetadata(title = title),
            toc = sections.indices.map { index: Int ->
                TocEntry(
                    title = "Section ${index + 1}",
                    locator = Locator(sectionIndex = index),
                )
            },
            sectionCount = sections.size,
            sectionLoader = { index: Int ->
                withContext(Dispatchers.IO) {
                    loadSection(txtSource, sections[index])
                }
            },
        )
    }

    private fun loadSection(source: TxtSource, section: TxtSection): List<TextBlock> {
        if (section.length == 0) return emptyList()

        val bytes: ByteArray = source.openSeeker().use { seeker: Seeker ->
            seeker.read(section.offset, section.length)
        }
        val text: String = String(bytes, charset)
            .let { value: String -> if (section.offset == 0L) value.removePrefix("\uFEFF") else value }

        return text
            .lineSequence()
            .map { line: String -> line.trim() }
            .filter { line: String -> line.isNotEmpty() }
            .map { line: String -> TextBlock.Paragraph(line) }
            .toList()
    }

    private fun BookSource.toTxtSource(): TxtSource = when (this) {
        is BookSource.FileSource -> FileTxtSource(file)
        is BookSource.BytesSource -> MemoryTxtSource(bytes)
        else -> MemoryTxtSource(open().use { stream -> stream.readBytes() })
    }

    private companion object {
        private const val DEFAULT_SECTION_SIZE: Int = 4 * 1024
    }
}
