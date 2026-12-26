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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParser

// Serialize lookup and publication across opener instances, with bounded lock storage.
private val cacheLocks = List(64) { Mutex() }

/**
 * Opens FB2 files as section-indexed [TextBook] instances using a streaming XML pull parser.
 *
 * Embedded binary resources are read on demand with a second streaming pass. When a
 * [cacheRoot] is supplied, sections are written to disk during the first pass so that
 * reopening the book reads only the index and one section at a time.
 */
public class Fb2Opener internal constructor(
    private val newParser: () -> XmlPullParser,
    private val cacheRoot: Path?,
    private val cacheKeyOf: (BookSource) -> Fb2CacheKey,
) : BookOpener {

    /**
     * Opens FB2 books without a disk cache; a bounded window of sections stays in memory.
     * Seeking outside it reopens the source and parses up to the requested window.
     * Prefer the cache constructor for large books or frequent jumps.
     */
    public constructor() : this({ KXmlParser() }, cacheRoot = null, cacheKeyOf = ::defaultCacheKey)

    /**
     * Opens FB2 books using a disk cache rooted at [cacheRoot].
     *
     * [cacheKeyOf] must return a stable id plus size and last-modified timestamp so stale
     * caches are rebuilt when the source changes.
     */
    public constructor(
        cacheRoot: Path,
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
        val root: Path? = cacheRoot

        if (root != null) {
            val key: Fb2CacheKey = cacheKeyOf(source)
            val dir: Path = root.resolve(key.dirName)
            val cache = cacheLocks[key.dirName.hashCode().mod(cacheLocks.size)].withLock {
                Fb2Cache.openOrNull(dir, key) ?: buildCache(source, key, dir)
            }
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
                sectionLoader = { i: Int -> withContext(Dispatchers.IO) { cache.loadSection(i) } },
                resourceLoader = resources,
                onClose = { cache.close() },
            )
        } else {
            val window = Fb2SectionWindow(source, newParser)
            val metadata = window.index()
            TextBook(
                metadata = metadata.copy(title = metadata.title ?: fallbackTitle),
                toc = window.toc,
                sectionCount = window.toc.size,
                sectionLoader = window::load,
                resourceLoader = resources,
            )
        }
    }

    private suspend fun CoroutineScope.buildCache(source: BookSource, key: Fb2CacheKey, dir: Path): Fb2Cache {
        val fileSystem = FileSystem.SYSTEM
        val parent: Path = checkNotNull(dir.parent) { "FB2 cache directory must have a parent" }
        val tmp: Path = parent.resolve(dir.name + ".tmp")
        fileSystem.deleteRecursively(tmp, mustExist = false)
        fileSystem.createDirectories(tmp)
        try {
            Fb2CacheWriter(tmp).use { writer ->
                val metadata: BookMetadata = source.open().use { stream ->
                    Fb2Parser.parseStreaming(stream, newParser, checkCancelled = { ensureActive() }) {
                        writer.append(it)
                    }
                }
                writer.finish(metadata, key)
            }
            if (fileSystem.exists(dir)) {
                fileSystem.deleteRecursively(dir, mustExist = true)
            }
            fileSystem.atomicMove(tmp, dir)
        } finally {
            fileSystem.deleteRecursively(tmp, mustExist = false)
        }
        return checkNotNull(Fb2Cache.openOrNull(dir, key)) { "FB2 cache is unreadable" }
    }

    private fun resourceLoader(source: BookSource): suspend (String) -> ByteArray? {
        val loader = Fb2ResourceLoader(source, newParser)
        return { ref: String ->
            withContext(Dispatchers.IO) { loader.load(ref) }
        }
    }
}
