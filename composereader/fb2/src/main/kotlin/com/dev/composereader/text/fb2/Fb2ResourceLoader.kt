package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.BookSource
import com.dev.composereader.text.fb2.parser.Fb2Parser
import com.dev.composereader.text.fb2.parser.PullParserFactory
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Loads embedded FB2 resources for one opened book.
 *
 * The first request builds a byte-range index of all `<binary>` elements in a single pass;
 * later requests seek directly to the payload. Decoded resources are kept in a small LRU
 * cache so repeated references do not re-read the source.
 */
internal class Fb2ResourceLoader(
    private val source: BookSource,
    private val newParser: PullParserFactory,
) {
    private val lock = Any()
    private var index: Fb2BinaryIndex? = null
    private var indexBuilt: Boolean = false
    private val cache = object : LinkedHashMap<String, ByteArray>(0, 0.75f, true) {}
    private var cachedBytes: Long = 0L

    suspend fun load(ref: String): ByteArray? {
        synchronized(lock) { cache[ref] }?.let { return it }
        val binaries: Fb2BinaryIndex? = ensureIndex()
        val bytes: ByteArray? = if (binaries != null) {
            binaries.read(ref)
        } else {
            readFallback(ref)
        }
        if (bytes != null) putCached(ref, bytes)
        return bytes
    }

    private suspend fun ensureIndex(): Fb2BinaryIndex? {
        synchronized(lock) {
            if (indexBuilt) return index
        }
        val context = currentCoroutineContext()
        return synchronized(lock) {
            if (indexBuilt) return index
            val built: Fb2BinaryIndex? = Fb2BinaryIndex.build(source) { context.ensureActive() }
            index = built
            indexBuilt = true
            built
        }
    }

    private fun readFallback(ref: String): ByteArray? = try {
        when (source) {
            is BookSource.BytesSource -> source.bytes.inputStream().use { stream ->
                Fb2Parser.readBinary(stream, id = ref, newParser = newParser)
            }
            else -> source.open().use { stream ->
                Fb2Parser.readBinary(stream, id = ref, newParser = newParser)
            }
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: IOException) {
        null
    } catch (error: IllegalArgumentException) {
        null
    }

    private fun putCached(ref: String, bytes: ByteArray) {
        synchronized(lock) {
            val previous: ByteArray? = cache.put(ref, bytes)
            if (previous != null) cachedBytes -= previous.size.toLong()
            cachedBytes += bytes.size.toLong()
            val iterator = cache.entries.iterator()
            while (cachedBytes > MAX_CACHE_BYTES && iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.key == ref && cache.size == 1) break
                cachedBytes -= entry.value.size.toLong()
                iterator.remove()
            }
        }
    }

    private companion object {
        private const val MAX_CACHE_BYTES: Long = 8L * 1024L * 1024L
    }
}
