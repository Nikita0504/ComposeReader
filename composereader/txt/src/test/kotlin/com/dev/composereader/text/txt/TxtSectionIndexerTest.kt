package com.dev.composereader.text.txt

import com.dev.composereader.core.model.BookSource
import okio.Buffer
import okio.Source
import okio.Timeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

public class TxtSectionIndexerTest {

    @Test
    public fun `splits on newline boundaries and keeps whole file covered`() {
        val bytes: ByteArray = "aaaa\n\nbbbb\n\ncccc".toByteArray(Charsets.UTF_8)
        val source = MemoryTxtSource(bytes)

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 6)

        assertTrue(sections.size > 1)
        assertEquals(0L, sections.first().offset)
        assertCoverage(bytes, sections)
    }

    @Test
    public fun `empty source produces one empty section`() {
        val sections: List<TxtSection> = TxtSectionIndexer.build(MemoryTxtSource(ByteArray(0)), targetSize = 64)

        assertEquals(1, sections.size)
        assertEquals(0L, sections[0].offset)
        assertEquals(0, sections[0].length)
    }

    @Test
    public fun `no trailing newline is indexed as one tail section`() {
        val bytes: ByteArray = "One\nTwo".toByteArray(Charsets.UTF_8)
        val sections: List<TxtSection> = TxtSectionIndexer.build(MemoryTxtSource(bytes), targetSize = 4)

        assertCoverage(bytes, sections)
        assertEquals("One\nTwo", sections.joinToString(separator = "") { section ->
            String(bytes, section.offset.toInt(), section.length, Charsets.UTF_8)
        })
    }

    @Test
    public fun `prefers paragraph boundary after target within hard cap`() {
        val text: String = "Paragraph one line one\nParagraph one line two\n\nParagraph two"
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
        val source = MemoryTxtSource(bytes)

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 40)

        assertEquals(2, sections.size)
        val first: String = String(bytes, sections[0].offset.toInt(), sections[0].length, Charsets.UTF_8)
        val second: String = String(bytes, sections[1].offset.toInt(), sections[1].length, Charsets.UTF_8)
        assertEquals("Paragraph one line one\nParagraph one line two\n\n", first)
        assertEquals("Paragraph two", second)
    }

    @Test
    public fun `keeps a file without newlines in one section`() {
        val text: String = "x".repeat(100)
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
        val source = MemoryTxtSource(bytes)

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 10)

        assertEquals(1, sections.size)
        assertEquals(bytes.size.toLong(), sections.sumOf { it.length.toLong() })
        assertCoverage(bytes, sections)
    }

    @Test
    public fun `falls back to single newline before hard cap`() {
        val text: String = "aaaa\nbbbb\ncccc"
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
        val source = MemoryTxtSource(bytes)

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 8)

        assertEquals(2, sections.size)
        val first: String = String(bytes, sections[0].offset.toInt(), sections[0].length, Charsets.UTF_8)
        val second: String = String(bytes, sections[1].offset.toInt(), sections[1].length, Charsets.UTF_8)
        assertEquals("aaaa\nbbbb\n", first)
        assertEquals("cccc", second)
    }

    @Test
    public fun `long single line is never split`() {
        val text: String = "a".repeat(40_000)
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)

        val sections: List<TxtSection> = TxtSectionIndexer.build(MemoryTxtSource(bytes), targetSize = 4096)

        assertEquals(1, sections.size)
        assertCoverage(bytes, sections)
    }

    @Test
    public fun `does not split utf8 multibyte characters at hard cap`() {
        val text: String = "Привет".repeat(20)
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
        val source = MemoryTxtSource(bytes)

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 5)

        assertCoverage(bytes, sections)
        val decoded: List<String> = sections.map { section ->
            String(bytes, section.offset.toInt(), section.length, Charsets.UTF_8)
        }
        assertTrue(decoded.none { it.contains('\uFFFD') })
        assertEquals(text, decoded.joinToString(separator = ""))
    }

    @Test
    public fun `utf8 multibyte characters across 8kb buffer boundary are preserved`() {
        val prefix: String = "a".repeat(8191)
        val text: String = prefix + "Привет" + "\n" + "мир"
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
        val source: TxtSource = BookSource.BytesSource(name = "utf8.txt", bytes = bytes).toTxtSource()

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 4096)

        assertCoverage(bytes, sections)
        val decoded: List<String> = sections.map { section ->
            String(bytes, section.offset.toInt(), section.length, Charsets.UTF_8)
        }
        assertEquals(text, decoded.joinToString(separator = ""))
        assertTrue(decoded.none { it.contains('\uFFFD') })
    }

    @Test
    public fun `crlf paragraph boundary across 8kb buffer boundary is detected`() {
        val first: String = "x".repeat(8189)
        val second: String = "y".repeat(20)
        val bytes: ByteArray = (first + "\r\n\r\n" + second).toByteArray(Charsets.UTF_8)
        val source: TxtSource = BookSource.BytesSource(name = "crlf.txt", bytes = bytes).toTxtSource()

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 4096)

        assertEquals(2, sections.size)
        assertCoverage(bytes, sections)
        val firstSection: String = String(bytes, sections[0].offset.toInt(), sections[0].length, Charsets.UTF_8)
        val secondSection: String = String(bytes, sections[1].offset.toInt(), sections[1].length, Charsets.UTF_8)
        assertEquals(first + "\r\n\r\n", firstSection)
        assertEquals(second, secondSection)
    }

    @Test
    public fun `checks cancellation while indexing`() {
        val bytes: ByteArray = "a".repeat(20_000).toByteArray(Charsets.UTF_8)
        var checks: Int = 0

        TxtSectionIndexer.build(
            source = MemoryTxtSource(bytes),
            targetSize = 64,
            checkCancelled = { checks++ },
        )

        assertTrue(checks > 1)
    }

    @Test(expected = CancelledIndexException::class)
    public fun `propagates cancellation from checkCancelled`() {
        val bytes: ByteArray = "a".repeat(20_000).toByteArray(Charsets.UTF_8)

        TxtSectionIndexer.build(
            source = MemoryTxtSource(bytes),
            targetSize = 64,
            checkCancelled = { throw CancelledIndexException() },
        )
    }

    @Test
    public fun `handles trailing lf and trailing cr without lf`() {
        for (text in listOf("one\ntwo\n", "one\ntwo\n\r", "one\r\n\r\n")) {
            val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
            val sections: List<TxtSection> = TxtSectionIndexer.build(MemoryTxtSource(bytes), targetSize = 4)

            assertCoverage(bytes, sections)
            assertEquals(
                text,
                sections.joinToString(separator = "") { section ->
                    String(bytes, section.offset.toInt(), section.length, Charsets.UTF_8)
                },
            )
        }
    }

    @Test
    public fun `utf16 indexes newline boundaries with even offsets and full coverage`() {
        val text: String = "Первая строка\nВторая строка\r\n\r\nТретья"
        for (encoding in UTF16_ENCODINGS) {
            val bytes: ByteArray = encode(text, encoding)
            val sections: List<TxtSection> = TxtSectionIndexer.build(
                source = MemoryTxtSource(bytes),
                targetSize = 16,
                encoding = encoding,
            )

            assertTrue(sections.size > 1)
            assertTrue(sections.all { it.offset % 2L == 0L })
            assertCoverage(bytes, sections)
            val decoded: List<String> = sections.map { section ->
                decodeTxt(sectionBytes(bytes, section), encoding)
            }
            assertTrue(decoded.none { it.contains('\uFFFD') })
            assertEquals(text, decoded.joinToString(separator = ""))
        }
    }

    @Test
    public fun `utf16 does not split on 0x0a bytes inside code units`() {
        val text: String = "\u040A".repeat(500) + "\u0A00".repeat(500)
        for (encoding in UTF16_ENCODINGS) {
            val bytes: ByteArray = encode(text, encoding)
            val sections: List<TxtSection> = TxtSectionIndexer.build(
                source = MemoryTxtSource(bytes),
                targetSize = 8,
                encoding = encoding,
            )

            assertEquals(1, sections.size)
            assertCoverage(bytes, sections)
            assertEquals(text, decodeTxt(sectionBytes(bytes, sections.single()), encoding))
        }
    }

    @Test
    public fun `utf16 detects crlf paragraph boundary in both endiannesses`() {
        val text: String = "aaa\r\n\r\nbbb"
        for (encoding in UTF16_ENCODINGS) {
            val bytes: ByteArray = encode(text, encoding)
            val sections: List<TxtSection> = TxtSectionIndexer.build(
                source = MemoryTxtSource(bytes),
                targetSize = 4,
                encoding = encoding,
            )

            assertEquals(2, sections.size)
            assertCoverage(bytes, sections)
            assertEquals("aaa\r\n\r\n", decodeTxt(sectionBytes(bytes, sections[0]), encoding))
            assertEquals("bbb", decodeTxt(sectionBytes(bytes, sections[1]), encoding))
        }
    }

    @Test
    public fun `utf16 code unit is not broken at 8kb buffer boundary`() {
        val first: String = "a".repeat(4095)
        val second: String = "b".repeat(10)
        val text: String = first + "\n" + second
        for (encoding in UTF16_ENCODINGS) {
            val bytes: ByteArray = encode(text, encoding)
            val source = ChunkedTxtSource(bytes, maxChunk = 8191)
            val sections: List<TxtSection> = TxtSectionIndexer.build(
                source = source,
                targetSize = 100,
                encoding = encoding,
            )

            assertEquals(2, sections.size)
            assertCoverage(bytes, sections)
            assertEquals(first + "\n", decodeTxt(sectionBytes(bytes, sections[0]), encoding))
            assertEquals(second, decodeTxt(sectionBytes(bytes, sections[1]), encoding))
        }
    }

    @Test
    public fun `utf16 keeps surrogate pairs intact at section boundaries and eof`() {
        val text: String = "до \uD83D\uDE00\nпосле \uD83D\uDE00"
        for (encoding in UTF16_ENCODINGS) {
            val bytes: ByteArray = encode(text, encoding)
            val sections: List<TxtSection> = TxtSectionIndexer.build(
                source = MemoryTxtSource(bytes),
                targetSize = 4,
                encoding = encoding,
            )

            assertCoverage(bytes, sections)
            val decoded: List<String> = sections.map { section ->
                decodeTxt(sectionBytes(bytes, section), encoding)
            }
            assertTrue(decoded.none { it.contains('\uFFFD') })
            assertEquals(text, decoded.joinToString(separator = ""))
        }
    }

    @Test
    public fun `utf16 odd trailing byte stays in the last section`() {
        for (encoding in UTF16_ENCODINGS) {
            val bytes: ByteArray = encode("A\n", encoding) + byteArrayOf(0x42)
            val sections: List<TxtSection> = TxtSectionIndexer.build(
                source = MemoryTxtSource(bytes),
                targetSize = 2,
                encoding = encoding,
            )

            assertCoverage(bytes, sections)
            assertEquals(2, sections.size)
            assertTrue(sections[1].offset % 2L == 0L)
            assertEquals("A\n", decodeTxt(sectionBytes(bytes, sections[0]), encoding))
            assertEquals("\uFFFD", decodeTxt(sectionBytes(bytes, sections[1]), encoding))
        }
    }

    @Test
    public fun `utf16 checks cancellation while indexing`() {
        val bytes: ByteArray = "a".repeat(20_000).toByteArray(Charsets.UTF_16LE)
        var checks: Int = 0

        TxtSectionIndexer.build(
            source = MemoryTxtSource(bytes),
            targetSize = 64,
            encoding = TxtEncoding.UTF_16_LE,
            checkCancelled = { checks++ },
        )

        assertTrue(checks > 1)
    }

    @Test(expected = CancelledIndexException::class)
    public fun `utf16 propagates cancellation from checkCancelled`() {
        val bytes: ByteArray = "a".repeat(20_000).toByteArray(Charsets.UTF_16BE)

        TxtSectionIndexer.build(
            source = MemoryTxtSource(bytes),
            targetSize = 64,
            encoding = TxtEncoding.UTF_16_BE,
            checkCancelled = { throw CancelledIndexException() },
        )
    }

    private class ChunkedTxtSource(
        private val bytes: ByteArray,
        private val maxChunk: Int,
    ) : TxtSource {
        override fun open(offset: Long): Source = object : Source {
            private var position: Int = offset.toInt()
            private var closed: Boolean = false

            override fun read(sink: Buffer, byteCount: Long): Long {
                check(!closed)
                if (position >= bytes.size) return -1L
                val count: Int = minOf(byteCount, maxChunk.toLong(), (bytes.size - position).toLong()).toInt()
                sink.write(bytes, position, count)
                position += count
                return count.toLong()
            }

            override fun timeout(): Timeout = Timeout.NONE

            override fun close() {
                closed = true
            }
        }
    }

    private val UTF16_ENCODINGS: List<TxtEncoding> =
        listOf(TxtEncoding.UTF_16_LE, TxtEncoding.UTF_16_BE)

    private fun encode(text: String, encoding: TxtEncoding): ByteArray = when (encoding) {
        TxtEncoding.UTF_16_LE -> text.toByteArray(Charsets.UTF_16LE)
        TxtEncoding.UTF_16_BE -> text.toByteArray(Charsets.UTF_16BE)
        else -> error("Not UTF-16: $encoding")
    }

    private fun sectionBytes(bytes: ByteArray, section: TxtSection): ByteArray =
        bytes.copyOfRange(section.offset.toInt(), section.offset.toInt() + section.length)

    private class CancelledIndexException : RuntimeException("Indexing cancelled")

    private fun assertCoverage(bytes: ByteArray, sections: List<TxtSection>) {
        assertEquals(bytes.size.toLong(), sections.sumOf { it.length.toLong() })
        var expectedOffset = 0L
        for (section in sections) {
            assertEquals(expectedOffset, section.offset)
            expectedOffset += section.length.toLong()
        }
        assertEquals(bytes.toList(), sections.flatMap { section ->
            bytes.copyOfRange(section.offset.toInt(), section.offset.toInt() + section.length).toList()
        })
    }
}
