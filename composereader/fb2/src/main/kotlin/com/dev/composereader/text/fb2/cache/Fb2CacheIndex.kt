package com.dev.composereader.text.fb2.cache

import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.text.fb2.Fb2CacheKey
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

internal const val FB2_CACHE_MAGIC: Int = 0x46423243
internal const val FB2_CACHE_VERSION: Int = 2

internal data class Fb2IndexEntry(
    val offset: Long,
    val length: Int,
    val title: String?,
    val level: Int,
    val continuation: Boolean,
)

internal data class Fb2Index(
    val metadata: BookMetadata,
    val entries: List<Fb2IndexEntry>,
)

internal fun writeIndex(file: File, key: Fb2CacheKey, index: Fb2Index) {
    DataOutputStream(file.outputStream().buffered()).use { out ->
        out.writeInt(FB2_CACHE_MAGIC)
        out.writeInt(FB2_CACHE_VERSION)
        out.writeLong(key.size)
        out.writeLong(key.lastModified)
        out.writeNullable(index.metadata.title)
        out.writeNullable(index.metadata.author)
        out.writeNullable(index.metadata.coverImageRef)
        out.writeInt(index.entries.size)
        for (entry: Fb2IndexEntry in index.entries) {
            out.writeLong(entry.offset)
            out.writeInt(entry.length)
            out.writeNullable(entry.title)
            out.writeInt(entry.level)
            out.writeBoolean(entry.continuation)
        }
    }
}

internal fun readIndex(file: File, key: Fb2CacheKey): Fb2Index =
    DataInputStream(file.inputStream().buffered()).use { inp ->
        require(inp.readInt() == FB2_CACHE_MAGIC) { "Not an FB2 cache index" }
        require(inp.readInt() == FB2_CACHE_VERSION) { "Unsupported FB2 cache version" }
        require(inp.readLong() == key.size && inp.readLong() == key.lastModified) {
            "FB2 cache key mismatch"
        }
        val metadata = BookMetadata(
            title = inp.readNullable(),
            author = inp.readNullable(),
            coverImageRef = inp.readNullable(),
        )
        val entries: List<Fb2IndexEntry> = List(size = inp.readInt()) {
            Fb2IndexEntry(
                offset = inp.readLong(),
                length = inp.readInt(),
                title = inp.readNullable(),
                level = inp.readInt(),
                continuation = inp.readBoolean(),
            )
        }
        Fb2Index(metadata, entries)
    }
