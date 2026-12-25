package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

public class Fb2OpenerTest {

    @get:Rule
    public val tmp: TemporaryFolder = TemporaryFolder()

    @Test
    public fun `parses metadata sections and spans`() {
        runBlocking {
            val book: Book = Fb2Opener().open(BookSource.BytesSource(name = "simple.fb2", bytes = fixture("simple.fb2")))

            assertEquals("Demo Book", book.metadata.title)
            assertEquals("Jane Doe", book.metadata.author)
            assertEquals(2, book.sectionCount)
            assertEquals("Chapter One", book.toc[0].title)
            assertEquals(0, book.toc[0].locator.sectionIndex)

            val first: List<TextBlock> = book.loadSection(0)
            assertTrue(first.first() is TextBlock.Heading)
            val paragraph: TextBlock.Paragraph = first.filterIsInstance<TextBlock.Paragraph>().first()
            assertTrue(paragraph.spans.any { it.type == SpanType.Bold })
            book.close()
        }
    }

    @Test
    public fun `reads bom crlf windows-1251 and empty fixtures`() {
        runBlocking {
            val bom: Book = Fb2Opener().open(BookSource.BytesSource(name = "bom.fb2", bytes = fixture("bom.fb2")))
            assertEquals("Demo Book", bom.metadata.title)

            val crlf: Book = Fb2Opener().open(BookSource.BytesSource(name = "crlf.fb2", bytes = fixture("crlf.fb2")))
            assertEquals(2, crlf.sectionCount)

            val win: Book = Fb2Opener().open(BookSource.BytesSource(name = "windows-1251.fb2", bytes = fixture("windows-1251.fb2")))
            assertEquals("Привет", win.metadata.title)
            val heading: TextBlock.Heading = win.loadSection(0).first() as TextBlock.Heading
            assertEquals("Глава", heading.text)

            val empty: Book = Fb2Opener().open(BookSource.BytesSource(name = "empty.fb2", bytes = fixture("empty.fb2")))
            assertEquals(0, empty.sectionCount)

            val noNl: Book = Fb2Opener().open(BookSource.BytesSource(name = "no-trailing-newline.fb2", bytes = fixture("no-trailing-newline.fb2")))
            assertEquals(1, noNl.sectionCount)
        }
    }

    @Test
    public fun `can open only fb2 names`() {
        val opener = Fb2Opener()
        assertTrue(opener.canOpen(BookSource.BytesSource(name = "book.fb2", bytes = ByteArray(0))))
        assertFalse(opener.canOpen(BookSource.BytesSource(name = "book.txt", bytes = ByteArray(0))))
        assertFalse(opener.canOpen(BookSource.BytesSource(name = null, bytes = ByteArray(0))))
    }

    private fun fixture(name: String): ByteArray {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "Missing fixture: $name"
        }
        return stream.use { it.readBytes() }
    }

    @Test
    public fun `loads embedded image resource lazily`() {
        runBlocking {
            val bytes = """<?xml version="1.0" encoding="utf-8"?>
                <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
                <description><title-info><book-title>Img</book-title></title-info></description>
                <body><section><image l:href="#pic.png"/><p>text</p></section></body>
                <binary id="pic.png" content-type="image/png">aGVsbG8=</binary>
                </FictionBook>""".trimIndent().toByteArray()
            val book: Book = Fb2Opener().open(BookSource.BytesSource(name = "img.fb2", bytes = bytes))
            val image = book.loadSection(0).filterIsInstance<TextBlock.Image>().single()
            assertEquals("pic.png", image.ref)
            assertEquals("hello", book.loadResource("pic.png")?.toString(Charsets.UTF_8))
            assertNull(book.loadResource("missing"))
            book.close()
        }
    }

    @Test
    public fun `reads multiple binary resources from file source`() {
        runBlocking {
            val xml = """<?xml version="1.0" encoding="utf-8"?>
                <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
                <body><section><image l:href="#first.png"/><image l:href="#second.png"/></section></body>
                <binary id="first.png" content-type="image/png">aGVsbG8=</binary>
                <binary id="second.png" content-type="image/png">d29ybGQ=</binary>
                </FictionBook>""".trimIndent()
            val file: File = tmp.newFile("binaries.fb2")
            file.writeText(xml)

            val book: Book = Fb2Opener().open(BookSource.FileSource(file.toOkioPath()))
            assertEquals("hello", book.loadResource("first.png")?.toString(Charsets.UTF_8))
            assertEquals("world", book.loadResource("second.png")?.toString(Charsets.UTF_8))
            assertNull(book.loadResource("missing.png"))
            book.close()
        }
    }

    @Test
    public fun `reads binary resources from utf16 source`() {
        runBlocking {
            val xml = """<?xml version="1.0" encoding="utf-16"?>
                <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
                <body><section><image l:href="#pic.png"/></section></body>
                <binary id="pic.png" content-type="image/png">aGVsbG8=</binary>
                </FictionBook>""".trimIndent()
            val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + xml.toByteArray(Charsets.UTF_16LE)
            val book: Book = Fb2Opener().open(BookSource.BytesSource(name = "utf16.fb2", bytes = bytes))
            assertEquals("hello", book.loadResource("pic.png")?.toString(Charsets.UTF_8))
            book.close()
        }
    }

    @Test
    public fun `malformed binary resource returns null`() {
        runBlocking {
            val bytes = """<?xml version="1.0" encoding="utf-8"?>
                <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
                <body><section><image l:href="#pic.png"/></section></body>
                <binary id="pic.png">not-base64!!</binary>
                </FictionBook>""".trimIndent().toByteArray()
            val book: Book = Fb2Opener().open(BookSource.BytesSource(name = "bad.fb2", bytes = bytes))
            assertNull(book.loadResource("pic.png"))
            book.close()
        }
    }

    @Test
    public fun `disk cached opener builds once reuses index and rebuilds on key change`() {
        runBlocking {
            val cacheRoot = tmp.newFolder("cache").toOkioPath()
            var version = 1L
            val opener = Fb2Opener(
                cacheRoot = cacheRoot,
                cacheKeyOf = { Fb2CacheKey(id = "cached-book", size = 1L, lastModified = version) },
            )
            val firstXml = fb2Xml("Первая", "aGVsbG8=")
            val secondXml = fb2Xml("Вторая", "d29ybGQ=")
            val dir = cacheRoot.resolve(Fb2CacheKey("cached-book", 1L, 1L).dirName)

            val first: Book = opener.open(BookSource.BytesSource(name = "cached.fb2", bytes = firstXml))
            assertEquals("Первая", first.metadata.title)
            assertEquals(listOf("Глава"), first.toc.map { it.title })
            assertEquals("Первая", textOf(first.loadSection(0)))
            assertEquals("hello", first.loadResource("pic.png")?.toString(Charsets.UTF_8))
            first.close()
            assertTrue(FileSystem.SYSTEM.exists(dir.resolve("index.bin")))
            assertTrue(FileSystem.SYSTEM.exists(dir.resolve("sections.bin")))

            val reused: Book = opener.open(BookSource.BytesSource(name = "cached.fb2", bytes = firstXml))
            assertEquals("Первая", reused.metadata.title)
            assertEquals("Первая", textOf(reused.loadSection(0)))
            assertEquals("hello", reused.loadResource("pic.png")?.toString(Charsets.UTF_8))
            reused.close()

            version = 2L
            val rebuilt: Book = opener.open(BookSource.BytesSource(name = "cached.fb2", bytes = secondXml))
            assertEquals("Вторая", rebuilt.metadata.title)
            assertEquals("Вторая", textOf(rebuilt.loadSection(0)))
            assertEquals("world", rebuilt.loadResource("pic.png")?.toString(Charsets.UTF_8))
            rebuilt.close()
            assertTrue(dir.toFile().deleteRecursively())
        }
    }

    private fun textOf(blocks: List<TextBlock>): String = blocks.filterIsInstance<TextBlock.Paragraph>()
        .joinToString(separator = "") { it.text }

    private fun fb2Xml(title: String, base64: String): ByteArray = """<?xml version="1.0" encoding="utf-8"?>
        <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
        <description><title-info><book-title>$title</book-title></title-info></description>
        <body><section><title><p>Глава</p></title><image l:href="#pic.png"/><p>$title</p></section></body>
        <binary id="pic.png">$base64</binary>
        </FictionBook>""".trimIndent().toByteArray()
}


