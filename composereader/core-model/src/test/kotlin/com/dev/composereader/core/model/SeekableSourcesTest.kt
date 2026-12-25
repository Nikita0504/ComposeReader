package com.dev.composereader.core.model

import java.io.File
import okio.Path.Companion.toOkioPath
import okio.buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

public class SeekableSourcesTest {

    @Test
    public fun `bytes source provides fresh sequential and seekable readers`() {
        val bytes: ByteArray = "abcdefghij".toByteArray(Charsets.UTF_8)
        val source = BookSource.BytesSource(name = "bytes.txt", bytes = bytes)

        assertEquals("bytes.txt", source.name)
        assertEquals(bytes.size.toLong(), source.size)
        source.open().use { input ->
            assertEquals(bytes.toList(), input.buffer().readByteArray().toList())
        }
        source.open().use { input ->
            assertEquals(bytes.toList(), input.buffer().readByteArray().toList())
        }
        source.openSeekable().use { seekable ->
            assertEquals(bytes.size.toLong(), seekable.size)
            assertEquals("cde", seekable.read(2L, 3).decodeToString())
            assertEquals("hij", seekable.read(7L, 10).decodeToString())
            assertTrue(seekable.read(bytes.size.toLong(), 4).isEmpty())
            assertTrue(seekable.read(0L, 0).isEmpty())
        }
    }

    @Test
    public fun `file source provides fresh sequential and seekable readers`() {
        val bytes: ByteArray = "abcdefghij".toByteArray(Charsets.UTF_8)
        val file: File = File.createTempFile("seekable-", ".txt")
        try {
            file.writeBytes(bytes)
            val source = BookSource.FileSource(file.toOkioPath())

            assertEquals(file.name, source.name)
            assertEquals(bytes.size.toLong(), source.size)
            source.open().use { input ->
                assertEquals(bytes.toList(), input.buffer().readByteArray().toList())
            }
            source.open().use { input ->
                assertEquals(bytes.toList(), input.buffer().readByteArray().toList())
            }
            source.openSeekable().use { seekable ->
                assertEquals(bytes.size.toLong(), seekable.size)
                assertEquals("cde", seekable.read(2L, 3).decodeToString())
                assertEquals("hij", seekable.read(7L, 10).decodeToString())
                assertTrue(seekable.read(bytes.size.toLong(), 4).isEmpty())
                assertTrue(seekable.read(0L, 0).isEmpty())
            }
        } finally {
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    public fun `seekable reader rejects negative offset`() {
        BookSource.BytesSource(bytes = ByteArray(4)).openSeekable().use { seekable ->
            seekable.read(-1L, 2)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    public fun `seekable reader rejects negative length`() {
        BookSource.BytesSource(bytes = ByteArray(4)).openSeekable().use { seekable ->
            seekable.read(0L, -1)
        }
    }
}
