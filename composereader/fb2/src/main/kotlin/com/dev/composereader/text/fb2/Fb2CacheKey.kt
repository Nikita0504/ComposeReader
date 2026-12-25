package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.BookSource
import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem

/**
 * Identity of a book source used to validate an on-disk FB2 cache.
 *
 * [id] should uniquely identify the source, while [size] and [lastModified] detect edits.
 */
public data class Fb2CacheKey(
    public val id: String,
    public val size: Long,
    public val lastModified: Long,
) {
    internal val dirName: String
        get() {
            val digest: String = id.encodeUtf8().sha256().hex()
            return digest.take(32)
        }
}

internal fun defaultCacheKey(source: BookSource): Fb2CacheKey = when (source) {
    is BookSource.FileSource -> {
        val metadata = FileSystem.SYSTEM.metadataOrNull(source.file)
        Fb2CacheKey(
            id = source.file.toString(),
            size = metadata?.size ?: 0L,
            lastModified = metadata?.lastModifiedAtMillis ?: 0L,
        )
    }
    is BookSource.BytesSource -> Fb2CacheKey(
        id = source.name ?: "memory",
        size = source.bytes.size.toLong(),
        lastModified = 0L,
    )
    else -> Fb2CacheKey(id = source.name ?: "unknown", size = 0L, lastModified = 0L)
}
