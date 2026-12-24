package com.dev.composereader.text.txt

import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.TextBlock
import java.io.File
import java.nio.charset.Charset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public class TxtOpenerTest {

    @Test
    public fun `opens txt and loads every section`() {
        runBlocking {
            val bytes: ByteArray = fixture("large.txt")
            val opener = TxtOpener(sectionSizeBytes = 128)
            val book: Book = opener.open(BookSource.BytesSource(name = "large.txt", bytes = bytes))

            assertTrue(opener.canOpen(BookSource.BytesSource(name = "large.txt", bytes = bytes)))
            assertTrue(book.sectionCount > 1)
            assertEquals(book.sectionCount, book.toc.size)

            for (index in 0 until book.sectionCount) {
                val blocks: List<TextBlock> = book.loadSection(index)
                assertTrue(blocks.all { it is TextBlock.Paragraph })
            }

            val first: TextBlock.Paragraph = book.loadSection(0).first() as TextBlock.Paragraph
            assertTrue(first.text.contains("Paragraph 1"))
            book.close()
        }
    }

    @Test
    public fun `reads bom crlf and no trailing newline fixtures`() {
        runBlocking {
            val bomBook: Book = TxtOpener().open(BookSource.BytesSource(name = "bom.txt", bytes = fixture("bom.txt")))
            val bomFirst: TextBlock.Paragraph = bomBook.loadSection(0).first() as TextBlock.Paragraph
            assertEquals("Hello", bomFirst.text)

            val crlfBook: Book = TxtOpener().open(BookSource.BytesSource(name = "crlf.txt", bytes = fixture("crlf.txt")))
            val crlfBlocks: List<TextBlock.Paragraph> = crlfBook.loadSection(0).filterIsInstance<TextBlock.Paragraph>()
            assertEquals(listOf("Alpha", "Beta", "Gamma"), crlfBlocks.map { it.text })

            val tailBook: Book = TxtOpener().open(BookSource.BytesSource(name = "no-trailing-newline.txt", bytes = fixture("no-trailing-newline.txt")))
            val tail: List<String> = tailBook.loadSection(0).filterIsInstance<TextBlock.Paragraph>().map { it.text }
            assertEquals(listOf("One", "Two"), tail)
        }
    }

    @Test
    public fun `reads windows-1251 and empty file`() {
        runBlocking {
            val opener = TxtOpener(charset = Charset.forName("windows-1251"))
            val book: Book = opener.open(BookSource.BytesSource(name = "windows-1251.txt", bytes = fixture("windows-1251.txt")))
            val lines: List<String> = book.loadSection(0).filterIsInstance<TextBlock.Paragraph>().map { it.text }
            assertEquals(listOf("Привет", "Мир"), lines)

            val empty: Book = TxtOpener().open(BookSource.BytesSource(name = "empty.txt", bytes = fixture("empty.txt")))
            assertEquals(1, empty.sectionCount)
            assertTrue(empty.loadSection(0).isEmpty())
        }
    }

    @Test
    public fun `can open only txt names`() {
        val opener = TxtOpener()
        assertTrue(opener.canOpen(BookSource.BytesSource(name = "book.TXT", bytes = ByteArray(0))))
        assertFalse(opener.canOpen(BookSource.BytesSource(name = "book.fb2", bytes = ByteArray(0))))
        assertFalse(opener.canOpen(BookSource.BytesSource(name = null, bytes = ByteArray(0))))
    }

    @Test
    public fun `opens file source with random access`() {
        runBlocking {
            val temp: File = File.createTempFile("reader-", ".txt")
            try {
                temp.writeBytes(fixture("large.txt"))
                val book: Book = TxtOpener(sectionSizeBytes = 128).open(BookSource.FileSource(temp))
                assertTrue(book.sectionCount > 1)
                assertTrue(book.loadSection(book.sectionCount - 1).isNotEmpty())
                book.close()
            } finally {
                temp.delete()
            }
        }
    }

    private fun fixture(name: String): ByteArray {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "Missing fixture: $name"
        }
        return stream.use { it.readBytes() }
    }
}
