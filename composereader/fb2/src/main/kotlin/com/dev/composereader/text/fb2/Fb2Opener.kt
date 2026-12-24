package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.BookOpener
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TocEntry
import com.dev.composereader.text.fb2.cache.Fb2Cache
import com.dev.composereader.text.fb2.cache.Fb2CacheWriter
import com.dev.composereader.text.fb2.cache.Fb2Index
import com.dev.composereader.text.fb2.cache.Fb2IndexEntry
import com.dev.composereader.text.fb2.parser.Fb2Parser
import com.dev.composereader.text.fb2.parser.Fb2Section
import com.dev.composereader.text.fb2.parser.ParsedFb2
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParser

/**
 * Opens FB2 files as section-indexed [TextBook] instances using a streaming XML pull parser.
 *
 * Embedded binary resources are read on demand with a second streaming pass. When a
 * [cacheRoot] is supplied, sections are written to disk during the first pass so that
 * reopening the book reads only the index and one section at a time.
 */
public class Fb2Opener internal constructor(
    private val newParser: () -> XmlPullParser,
    private val cacheRoot: File?,
    private val cacheKeyOf: (BookSource) -> Fb2CacheKey,
) : BookOpener {

    /**
     * Opens FB2 books without a disk cache; all parsed sections are kept in memory.
     */
    public constructor() : this({ KXmlParser() }, cacheRoot = null, cacheKeyOf = ::defaultCacheKey)

    /**
     * Opens FB2 books using a disk cache rooted at [cacheRoot].
     *
     * [cacheKeyOf] must return a stable id plus size and last-modified timestamp so stale
     * caches are rebuilt when the source changes.
     */
    public constructor(
        cacheRoot: File,
        cacheKeyOf: (BookSource) -> Fb2CacheKey,
    ) : this({ KXmlParser() }, cacheRoot, cacheKeyOf)

    override fun canOpen(source: BookSource): Boolean {
        return source.name?.endsWith(".fb2", ignoreCase = true) == true
    }

    override suspend fun open(source: BookSource): Book = withContext(Dispatchers.IO) {
        val fallbackTitle: String? = source.name
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }
        val resources: suspend (String) -> ByteArray? = resourceLoader(source)
        val root: File? = cacheRoot

        if (root != null) {
            val key: Fb2CacheKey = cacheKeyOf(source)
            val dir = File(root, key.dirName)
            val cache: Fb2Cache = Fb2Cache.openOrNull(dir, key) ?: buildCache(source, key, dir)
            val index: Fb2Index = cache.index
            val toc: List<TocEntry> = index.entries.mapIndexedNotNull { i: Int, e: Fb2IndexEntry ->
                if (e.title != null && !e.continuation) {
                    TocEntry(title = e.title, locator = Locator(sectionIndex = i))
                } else {
                    null
                }
            }.ifEmpty {
                listOf(TocEntry(index.metadata.title ?: fallbackTitle ?: "Book", Locator(sectionIndex = 0)))
            }
            TextBook(
                metadata = BookMetadata(
                    title = index.metadata.title ?: fallbackTitle,
                    author = index.metadata.author,
                    coverImageRef = index.metadata.coverImageRef,
                ),
                toc = toc,
                sectionCount = index.entries.size,
                sectionLoader = { i: Int -> cache.loadSection(i) },
                resourceLoader = resources,
                onClose = { cache.close() },
            )
        } else {
            val parsed: ParsedFb2 = source.openStream().use { stream ->
                Fb2Parser.parse(stream, newParser) { ensureActive() }
            }
            TextBook(
                metadata = BookMetadata(
                    title = parsed.metadata.title ?: fallbackTitle,
                    author = parsed.metadata.author,
                    coverImageRef = parsed.metadata.coverImageRef,
                ),
                toc = parsed.sections.mapIndexed { index: Int, section: Fb2Section ->
                    TocEntry(
                        title = section.title ?: "Section ${index + 1}",
                        locator = Locator(sectionIndex = index),
                    )
                },
                sectionCount = parsed.sections.size,
                sectionLoader = { index: Int -> parsed.sections[index].blocks },
                resourceLoader = resources,
            )
        }
    }

    private suspend fun CoroutineScope.buildCache(source: BookSource, key: Fb2CacheKey, dir: File): Fb2Cache {
        val tmp = File(dir.parentFile, dir.name + ".tmp")
        tmp.deleteRecursively()
        check(tmp.mkdirs()) { "Cannot create FB2 cache directory" }
        try {
            Fb2CacheWriter(tmp).use { writer ->
                val metadata: BookMetadata = source.openStream().use { stream ->
                    Fb2Parser.parseStreaming(stream, newParser, checkCancelled = { ensureActive() }) {
                        writer.append(it)
                    }
                }
                writer.finish(metadata, key)
            }
            if (dir.exists()) check(dir.deleteRecursively()) { "Cannot replace FB2 cache" }
            check(tmp.renameTo(dir)) { "Cannot publish FB2 cache" }
        } finally {
            tmp.deleteRecursively()
        }
        return checkNotNull(Fb2Cache.openOrNull(dir, key)) { "FB2 cache is unreadable" }
    }

    private fun resourceLoader(source: BookSource): suspend (String) -> ByteArray? {
        val loader = Fb2ResourceLoader(source, newParser)
        return { ref: String ->
            withContext(Dispatchers.IO) { loader.load(ref) }
        }
    }

    private fun BookSource.openStream(): InputStream = when (this) {
        is BookSource.BytesSource -> ByteArrayInputStream(bytes)
        else -> open()
    }
}
