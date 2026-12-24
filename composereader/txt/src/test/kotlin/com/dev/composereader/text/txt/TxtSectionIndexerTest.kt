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
    public fun `does not split on single newline when paragraph break exists after target size`() {
        val text: String = "Paragraph one line one\nParagraph one line two\n\nParagraph two"
        val bytes: ByteArray = text.toByteArray(Charsets.UTF_8)
        val source = MemoryTxtSource(bytes)

        val sections: List<TxtSection> = TxtSectionIndexer.build(source, targetSize = 10)

        assertEquals(2, sections.size)
        val first: String = String(bytes, sections[0].offset.toInt(), sections[0].length, Charsets.UTF_8)
        val second: String = String(bytes, sections[1].offset.toInt(), sections[1].length, Charsets.UTF_8)
        assertEquals("Paragraph one line one\nParagraph one line two\n\n", first)
        assertEquals("Paragraph two", second)
    }
}
