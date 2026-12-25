package com.dev.composereader.text.fb2.cache

import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.text.fb2.Fb2CacheKey
import okio.EOFException
import okio.FileHandle
import okio.FileSystem
import okio.IOException
import okio.Path

/** Reads decoded section blocks from an FB2 disk cache by byte range. */
internal class Fb2Cache private constructor(
    val index: Fb2Index,
    private val file: FileHandle,
) : AutoCloseable {

    private val lock = Any()
    private var closed = false

    fun loadSection(index: Int): List<TextBlock> {
        val entry: Fb2IndexEntry = this.index.entries[index]
        val bytes = ByteArray(entry.length)
        var position: Long = entry.offset
        var loaded = 0
        synchronized(lock) {
            check(!closed) { "FB2 cache is closed" }
            while (loaded < entry.length) {
                val read: Int = file.read(position, bytes, loaded, entry.length - loaded)
                if (read < 0) throw EOFException("Truncated FB2 cache")
                loaded += read
                position += read.toLong()
            }
        }
        return decodeBlocks(bytes)
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            file.close()
        }
    }

    internal companion object {
        fun openOrNull(dir: Path, key: Fb2CacheKey): Fb2Cache? = try {
            val indexFile = dir.resolve("index.bin")
            if (!FileSystem.SYSTEM.exists(indexFile)) {
                null
            } else {
                val index: Fb2Index = readIndex(indexFile, key)
                Fb2Cache(index, FileSystem.SYSTEM.openReadOnly(dir.resolve("sections.bin")))
            }
        } catch (error: IOException) {
            null
        } catch (error: IllegalArgumentException) {
            null
        }
    }
}
