package com.dev.composereader.compose.render

import androidx.compose.ui.graphics.ImageBitmap

internal object BookImageCache {
    private const val MAX_ENTRIES: Int = 8

    private val entries = object : LinkedHashMap<Key, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, ImageBitmap>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(bookId: Int, ref: String): ImageBitmap? = entries[Key(bookId = bookId, ref = ref)]

    @Synchronized
    fun put(bookId: Int, ref: String, bitmap: ImageBitmap) {
        entries[Key(bookId = bookId, ref = ref)] = bitmap
    }

    private data class Key(
        val bookId: Int,
        val ref: String,
    )
}
