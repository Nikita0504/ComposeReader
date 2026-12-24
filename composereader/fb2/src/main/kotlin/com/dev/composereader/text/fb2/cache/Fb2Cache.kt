package com.dev.composereader.text.fb2.cache

import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.text.fb2.Fb2CacheKey
import java.io.Closeable
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/** Reads decoded section blocks from an FB2 disk cache by byte range. */
internal class Fb2Cache private constructor(
    val index: Fb2Index,
    private val file: RandomAccessFile,
) : Closeable {

    private val lock = Any()
    private var closed = false

    fun loadSection(index: Int): List<TextBlock> {
        val entry: Fb2IndexEntry = this.index.entries[index]
        val buffer: ByteBuffer = ByteBuffer.allocate(entry.length)
        var position: Long = entry.offset
        synchronized(lock) {
            check(!closed) { "FB2 cache is closed" }
            while (buffer.hasRemaining()) {
                val read: Int = file.channel.read(buffer, position)
                if (read < 0) throw EOFException("Truncated FB2 cache")
                position += read
            }
        }
        return decodeBlocks(buffer.array())
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            file.close()
        }
    }

    internal companion object {
        fun openOrNull(dir: File, key: Fb2CacheKey): Fb2Cache? = try {
            val indexFile = File(dir, "index.bin")
            if (!indexFile.isFile) null else {
                val index: Fb2Index = readIndex(indexFile, key)
                Fb2Cache(index, RandomAccessFile(File(dir, "sections.bin"), "r"))
            }
        } catch (error: IOException) {
            null
        } catch (error: IllegalArgumentException) {
            null
        }
    }
}
