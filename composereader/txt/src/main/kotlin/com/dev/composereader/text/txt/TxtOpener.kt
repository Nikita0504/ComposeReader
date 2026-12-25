package com.dev.composereader.text.txt

import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.BookOpener
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okio.buffer

/**
 * Opens plain text files as section-indexed [TextBook] instances.
 *
 * The opener builds a cheap byte-offset index once and reads section content on demand.
 * Section boundaries are placed on newline bytes, so UTF-8 and single-byte encodings such
 * as Windows-1251 are safe. UTF-16 is not supported.
 */
public class TxtOpener(
    private val encoding: TxtEncoding = TxtEncoding.UTF_8,
    private val sectionSizeBytes: Int = DEFAULT_SECTION_SIZE,
) : BookOpener {

    override fun canOpen(source: BookSource): Boolean {
        return source.name?.endsWith(".txt", ignoreCase = true) == true
    }

    override suspend fun open(source: BookSource): Book = withContext(Dispatchers.IO) {
        val txtSource: TxtSource = source.toTxtSource()
        val sections: List<TxtSection> = TxtSectionIndexer.build(
            source = txtSource,
            targetSize = sectionSizeBytes,
            checkCancelled = { ensureActive() },
        )
        val title: String? = source.name
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }

        TextBook(
            metadata = BookMetadata(title = title),
            toc = emptyList(),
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

        val bytes: ByteArray = source.open(section.offset).use { input ->
            input.buffer().readByteArray(section.length.toLong())
        }
        val text: String = decodeTxt(bytes, encoding)
            .let { value: String -> if (section.offset == 0L) value.removePrefix("\uFEFF") else value }

        return text
            .lineSequence()
            .map { line: String -> line.trim() }
            .filter { line: String -> line.isNotEmpty() }
            .map { line: String -> TextBlock.Paragraph(line) }
            .toList()
    }

    private companion object {
        private const val DEFAULT_SECTION_SIZE: Int = 4 * 1024
    }
}
