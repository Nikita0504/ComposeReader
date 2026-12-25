package com.dev.composereader.text.fb2.cache

import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextSpan
import com.dev.composereader.text.fb2.Fb2CacheKey
import com.dev.composereader.text.fb2.parser.Fb2Parser
import com.dev.composereader.text.fb2.parser.Fb2Section
import com.dev.composereader.text.fb2.parser.PullParserFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import okio.Buffer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okio.buffer
import org.kxml2.io.KXmlParser

public class Fb2CacheTest {

    @get:Rule
    public val tmp: TemporaryFolder = TemporaryFolder()

    private val newParser: PullParserFactory = { KXmlParser() }

    @Test
    public fun `flat paragraphs are split by size budget`() {
        val body = (1..1000).joinToString(separator = "") { "<p>${"x".repeat(100)}</p>" }
        val sections = mutableListOf<Fb2Section>()
        Fb2Parser.parseStreaming(
            Buffer().write("<FictionBook><body>$body</body></FictionBook>".toByteArray()),
            newParser = newParser,
            maxSectionChars = 10_000,
        ) { sections.add(it) }

        assertTrue(sections.size >= 10)
        assertTrue(sections.all { section ->
            section.blocks.sumOf { (it as TextBlock.Paragraph).text.length } <= 10_100
        })
    }

    @Test
    public fun `text after nested section becomes a continuation in order`() {
        val xml = "<FictionBook><body><section><title><p>A</p></title><p>1</p>" +
            "<section><title><p>B</p></title><p>2</p></section><p>3</p></section></body></FictionBook>"
        val sections = Fb2Parser.parse(Buffer().write(xml.toByteArray()), newParser).sections

        assertEquals(listOf("A", "B", null), sections.map { it.title })
        assertEquals(listOf(false, false, true), sections.map { it.continuation })
        assertEquals(listOf("A", "1", "B", "2", "3"), sections.flatMap { section ->
            section.blocks.map { block ->
                when (block) {
                    is TextBlock.Heading -> block.text
                    is TextBlock.Paragraph -> block.text
                    is TextBlock.Image -> block.ref
                }
            }
        })
    }

    @Test
    public fun `cache roundtrip preserves all block types and spans`() {
        val key = Fb2CacheKey("book", size = 100, lastModified = 1)
        val dir = tmp.newFolder("cache").toOkioPath()
        val blocks = listOf<TextBlock>(
            TextBlock.Heading(level = 3, text = "Глава «1»"),
            TextBlock.Paragraph(
                text = "bold & link 😀",
                spans = listOf(
                    TextSpan(0, 4, SpanType.Bold),
                    TextSpan(5, 9, SpanType.Link, href = "#n1"),
                ),
            ),
            TextBlock.Image(ref = "img_0", alt = "cover"),
            TextBlock.Image(ref = "img_1"),
        )
        Fb2CacheWriter(dir).use { writer ->
            writer.append(Fb2Section("Глава «1»", blocks, level = 2, continuation = false))
            writer.finish(BookMetadata(title = "Книга", author = "Автор", coverImageRef = "img_0"), key)
        }

        checkNotNull(Fb2Cache.openOrNull(dir, key)).use { cache ->
            assertEquals("Книга", cache.index.metadata.title)
            assertEquals("Автор", cache.index.metadata.author)
            assertEquals("img_0", cache.index.metadata.coverImageRef)
            assertEquals(1, cache.index.entries.size)
            assertEquals("Глава «1»", cache.index.entries.single().title)
            assertEquals(2, cache.index.entries.single().level)
            assertEquals(false, cache.index.entries.single().continuation)
            assertEquals(blocks, cache.loadSection(0))
        }
    }

    @Test
    public fun `cache invalidates on key mismatch and corrupt index`() {
        val key = Fb2CacheKey("book", size = 100, lastModified = 1)
        val dir = tmp.newFolder("c").toOkioPath()
        Fb2CacheWriter(dir).use { writer ->
            writer.append(Fb2Section("T", listOf(TextBlock.Paragraph("hi", emptyList())), 1, false))
            writer.finish(BookMetadata(title = "T", author = null, coverImageRef = null), key)
        }
        checkNotNull(Fb2Cache.openOrNull(dir, key)).use { cache ->
            assertEquals(listOf<TextBlock>(TextBlock.Paragraph("hi", emptyList())), cache.loadSection(0))
        }
        assertNull(Fb2Cache.openOrNull(dir, key.copy(size = 101)))
        assertNull(Fb2Cache.openOrNull(dir, key.copy(lastModified = 2)))

        FileSystem.SYSTEM.sink(dir.resolve("index.bin")).buffer().use { it.write(byteArrayOf(1, 2, 3)) }
        assertNull(Fb2Cache.openOrNull(dir, key))
    }
}
