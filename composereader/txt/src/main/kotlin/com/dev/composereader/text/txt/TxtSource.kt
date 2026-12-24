package com.dev.composereader.text.txt

import java.io.File

/**
 * Abstraction over a TXT source that can be indexed and read by byte offset.
 */
internal sealed interface TxtSource {
    /**
     * Total size in bytes.
     */
    val size: Long

    /**
     * Opens a fresh [Seeker] for random access reads.
     */
    fun openSeeker(): Seeker
}

internal class FileTxtSource(
    private val file: File,
) : TxtSource {
    override val size: Long
        get() = file.length()

    override fun openSeeker(): Seeker = FileSeeker(java.io.RandomAccessFile(file, "r"))
}

internal class MemoryTxtSource(
    private val bytes: ByteArray,
) : TxtSource {
    override val size: Long
        get() = bytes.size.toLong()

    override fun openSeeker(): Seeker = MemorySeeker(bytes)
}
