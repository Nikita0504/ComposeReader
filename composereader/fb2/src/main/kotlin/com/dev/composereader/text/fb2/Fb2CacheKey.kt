package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.BookSource
import java.security.MessageDigest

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
            val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(id.toByteArray(Charsets.UTF_8))
            return digest.joinToString(separator = "") { "%02x".format(it) }.take(32)
        }
}

internal fun defaultCacheKey(source: BookSource): Fb2CacheKey = when (source) {
    is BookSource.FileSource -> Fb2CacheKey(
        id = source.file.absolutePath,
        size = source.file.length(),
        lastModified = source.file.lastModified(),
    )
    is BookSource.BytesSource -> Fb2CacheKey(
        id = source.name ?: "memory",
        size = source.bytes.size.toLong(),
        lastModified = 0L,
    )
    else -> Fb2CacheKey(id = source.name ?: "unknown", size = 0L, lastModified = 0L)
}
