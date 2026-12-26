package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TocEntry
import com.dev.composereader.text.fb2.parser.Fb2Parser
import com.dev.composereader.text.fb2.parser.PullParserFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val WINDOW_SIZE = 64

/** Keeps the TOC and a bounded range of decoded sections for sources without disk storage. */
internal class Fb2SectionWindow(
    private val source: BookSource,
    private val newParser: PullParserFactory,
) {
    private val mutex = Mutex()
    private var start = 0
    private var blocks = listOf<List<TextBlock>>()
    private val entries = mutableListOf<TocEntry>()
    val toc: List<TocEntry> get() = entries

    suspend fun index(): BookMetadata = read(0, indexing = true)

    suspend fun load(index: Int): List<TextBlock> = mutex.withLock {
        if (index - start !in blocks.indices) {
            // Keep nearby sections available for backwards scrolling and prefetch.
            read((index - WINDOW_SIZE / 4).coerceAtLeast(0), indexing = false)
        }
        checkNotNull(blocks.getOrNull(index - start)) { "FB2 source changed while reading" }
    }

    private suspend fun read(first: Int, indexing: Boolean): BookMetadata = withContext(Dispatchers.IO) {
        val window = mutableListOf<List<TextBlock>>()
        var i = 0
        val metadata = source.open().use { stream ->
            Fb2Parser.parseStreaming(
                stream, newParser,
                checkCancelled = { ensureActive() },
                stopRequested = { !indexing && window.size == WINDOW_SIZE },
            ) { section ->
                if (indexing) entries.add(TocEntry(section.title ?: "Section ${i + 1}", Locator(i)))
                if (i >= first && window.size < WINDOW_SIZE) window.add(section.blocks)
                i++
            }
        }
        start = first
        blocks = window
        metadata
    }
}
