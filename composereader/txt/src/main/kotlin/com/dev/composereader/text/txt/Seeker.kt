package com.dev.composereader.text.txt

import java.io.RandomAccessFile

/**
 * Random-access reader over a TXT source.
 */
internal interface Seeker : AutoCloseable {
    /**
     * Reads [length] bytes starting at [offset].
     */
    fun read(offset: Long, length: Int): ByteArray
}

internal class FileSeeker(
    private val file: RandomAccessFile,
) : Seeker {
    override fun read(offset: Long, length: Int): ByteArray {
        file.seek(offset)
        return ByteArray(length).also(file::readFully)
    }

    override fun close() {
        file.close()
    }
}

internal class MemorySeeker(
    private val bytes: ByteArray,
) : Seeker {
    override fun read(offset: Long, length: Int): ByteArray {
        val start: Int = offset.toInt()
        val end: Int = minOf(start + length, bytes.size)
        return bytes.copyOfRange(start, end)
    }

    override fun close(): Unit = Unit
}
