package com.dev.composereader.text.txt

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
        assertEquals(bytes.size.toLong(), sections.sumOf { it.length.toLong() })
        assertEquals(bytes.toList(), sections.flatMap { section ->
            source.openSeeker().use { seeker -> seeker.read(section.offset, section.length).toList() }
        })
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

        assertEquals(bytes.size.toLong(), sections.sumOf { it.length.toLong() })
        assertEquals("One\nTwo", String(bytes, Charsets.UTF_8))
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
    public fun `hard caps a file without newlines`() {
        val text: String = "x".repeat(100)
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
        val source = MemoryTxtSource(bytes)

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 10)

        assertEquals(bytes.size.toLong(), sections.sumOf { it.length.toLong() })
        assertTrue(sections.size > 1)
        assertTrue(sections.all { it.length <= 10 })
        val joined: String = sections.joinToString(separator = "") { section ->
            String(bytes, section.offset.toInt(), section.length, Charsets.UTF_8)
        }
        assertEquals(text, joined)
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
    public fun `does not split utf8 multibyte characters at hard cap`() {
        val text: String = "Привет".repeat(20)
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
        val source = MemoryTxtSource(bytes)

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 5, charset = Charsets.UTF_8)

        assertEquals(bytes.size.toLong(), sections.sumOf { it.length.toLong() })
        val decoded: List<String> = sections.map { section ->
            String(bytes, section.offset.toInt(), section.length, Charsets.UTF_8)
        }
        assertTrue(decoded.none { it.contains('\uFFFD') })
        assertEquals(text, decoded.joinToString(separator = ""))
    }
}
