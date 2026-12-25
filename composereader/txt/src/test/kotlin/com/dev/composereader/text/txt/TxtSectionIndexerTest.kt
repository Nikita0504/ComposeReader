package com.dev.composereader.text.txt

import com.dev.composereader.core.model.BookSource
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
