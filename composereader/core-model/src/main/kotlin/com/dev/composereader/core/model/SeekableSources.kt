package com.dev.composereader.core.model

import okio.FileHandle
import okio.FileSystem
import okio.Path

internal class FileSeekableSource(
    path: Path,
) : SeekableSource {
    private val handle: FileHandle = FileSystem.SYSTEM.openReadOnly(path)

    override val size: Long = handle.size()

    override fun read(offset: Long, length: Int): ByteArray {
        require(offset >= 0L) { "offset must be non-negative" }
        require(length >= 0) { "length must be non-negative" }
        if (length == 0 || offset >= size) return ByteArray(0)

        val wanted: Int = minOf(length.toLong(), size - offset).toInt()
        val bytes = ByteArray(wanted)
        var filled = 0
        while (filled < wanted) {
            val read: Int = handle.read(offset + filled.toLong(), bytes, filled, wanted - filled)
            if (read <= 0) break
            filled += read
        }
        return if (filled == wanted) bytes else bytes.copyOf(filled)
    }

    override fun close() {
        handle.close()
    }
}

internal class BytesSeekableSource(
    private val bytes: ByteArray,
) : SeekableSource {
    override val size: Long = bytes.size.toLong()

    override fun read(offset: Long, length: Int): ByteArray {
        require(offset >= 0L) { "offset must be non-negative" }
        require(length >= 0) { "length must be non-negative" }
        if (length == 0 || offset >= size) return ByteArray(0)

        val start: Int = offset.toInt()
        val end: Int = minOf(start + length, bytes.size)
        return bytes.copyOfRange(start, end)
    }

    override fun close(): Unit = Unit
}
