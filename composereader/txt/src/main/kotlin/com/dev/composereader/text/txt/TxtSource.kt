package com.dev.composereader.text.txt

import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.SeekableBookSource
import com.dev.composereader.core.model.SeekableSource
import okio.Buffer
import okio.Source
import okio.Timeout

/**
 * Opens sequential byte sources over a TXT book at a byte offset.
 */
internal interface TxtSource {
    /** Opens a fresh source positioned at [offset]. */
    fun open(offset: Long): Source
}

internal fun BookSource.toTxtSource(): TxtSource = when (this) {
    is SeekableBookSource -> SeekableTxtSource(this)
    else -> StreamingTxtSource(this)
}

internal class SeekableTxtSource(
    private val source: SeekableBookSource,
) : TxtSource {
    override fun open(offset: Long): Source = SeekableHandleSource(source.openSeekable(), offset)
}

internal class StreamingTxtSource(
    private val source: BookSource,
) : TxtSource {
    override fun open(offset: Long): Source {
        val opened: Source = source.open()
        if (offset <= 0L) return opened
        return try {
            skipFully(opened, offset)
            opened
        } catch (error: Exception) {
            opened.close()
            throw error
        }
    }
}

internal class MemoryTxtSource(
    private val bytes: ByteArray,
) : TxtSource {
    override fun open(offset: Long): Source {
        val source: Source = Buffer().write(bytes)
        if (offset > 0L) skipFully(source, offset)
        return source
    }
}

private class SeekableHandleSource(
    private val seekable: SeekableSource,
    offset: Long,
) : Source {
    private var position: Long = offset
    private var closed: Boolean = false

    override fun read(sink: Buffer, byteCount: Long): Long {
        check(!closed) { "TXT source is closed" }
        if (byteCount == 0L) return 0L
        if (position >= seekable.size) return -1L

        val wanted: Int = minOf(byteCount, seekable.size - position, Int.MAX_VALUE.toLong()).toInt()
        val bytes: ByteArray = seekable.read(position, wanted)
        if (bytes.isEmpty()) return -1L
        position += bytes.size.toLong()
        sink.write(bytes)
        return bytes.size.toLong()
    }

    override fun timeout(): Timeout = Timeout.NONE

    override fun close() {
        if (closed) return
        closed = true
        seekable.close()
    }
}

private fun skipFully(source: Source, count: Long) {
    val buffer = Buffer()
    var remaining: Long = count
    while (remaining > 0L) {
        val read: Long = source.read(buffer, minOf(remaining, SKIP_CHUNK_SIZE))
        if (read <= 0L) break
        buffer.clear()
        remaining -= read
    }
    buffer.clear()
}

private const val SKIP_CHUNK_SIZE: Long = 8L * 1024L
