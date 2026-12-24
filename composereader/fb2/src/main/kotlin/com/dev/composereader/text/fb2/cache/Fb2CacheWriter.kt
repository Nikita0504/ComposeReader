package com.dev.composereader.text.fb2.cache

import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.text.fb2.Fb2CacheKey
import com.dev.composereader.text.fb2.parser.Fb2Section
import java.io.Closeable
import java.io.File

/** Writes section payloads and their index into [dir]; index.bin is written last. */
internal class Fb2CacheWriter(dir: File) : Closeable {
    private val data = File(dir, "sections.bin").outputStream().buffered(64 * 1024)
    private val entries: MutableList<Fb2IndexEntry> = mutableListOf()
    private var offset: Long = 0L
    private val indexFile = File(dir, "index.bin")

    fun append(section: Fb2Section) {
        val bytes: ByteArray = encodeBlocks(section.blocks)
        data.write(bytes)
        entries.add(
            Fb2IndexEntry(
                offset = offset,
                length = bytes.size,
                title = section.title,
                level = section.level,
                continuation = section.continuation,
            )
        )
        offset += bytes.size
    }

    fun finish(metadata: BookMetadata, key: Fb2CacheKey) {
        data.flush()
        data.close()
        writeIndex(indexFile, key, Fb2Index(metadata, entries))
    }

    override fun close() {
        runCatching { data.close() }
    }
}
