package com.dev.composereader.text.txt

import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.SeekableBookSource
import com.dev.composereader.core.model.SeekableSource
import com.dev.composereader.core.model.TextBlock
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.Path.Companion.toOkioPath
import okio.Source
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
            assertTrue(book.toc.isEmpty())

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
            val opener = TxtOpener(encoding = TxtEncoding.Windows1251)
            val book: Book = opener.open(BookSource.BytesSource(name = "windows-1251.txt", bytes = fixture("windows-1251.txt")))
            val lines: List<String> = book.loadSection(0).filterIsInstance<TextBlock.Paragraph>().map { it.text }
            assertEquals(listOf("Привет", "Мир"), lines)

            val empty: Book = TxtOpener().open(BookSource.BytesSource(name = "empty.txt", bytes = fixture("empty.txt")))
            assertEquals(1, empty.sectionCount)
            assertTrue(empty.loadSection(0).isEmpty())
        }
    }

    @Test
    public fun `reads utf16 le and be with and without bom`() {
        runBlocking {
            val text: String = "Привет\nМир\r\n\r\nВторой"
            val cases: List<Pair<TxtEncoding, ByteArray>> = listOf(
                TxtEncoding.UTF_16_LE to byteArrayOf(0xFF.toByte(), 0xFE.toByte()),
                TxtEncoding.UTF_16_BE to byteArrayOf(0xFE.toByte(), 0xFF.toByte()),
            )
            for ((encoding, bom) in cases) {
                val body: ByteArray = when (encoding) {
                    TxtEncoding.UTF_16_LE -> text.toByteArray(Charsets.UTF_16LE)
                    TxtEncoding.UTF_16_BE -> text.toByteArray(Charsets.UTF_16BE)
                    else -> error("Not UTF-16: $encoding")
                }
                for (withBom in listOf(true, false)) {
                    val bytes: ByteArray = if (withBom) bom + body else body
                    val book: Book = TxtOpener(encoding = encoding, sectionSizeBytes = 16)
                        .open(BookSource.BytesSource(name = "utf16.txt", bytes = bytes))

                    assertTrue(book.toc.isEmpty())
                    assertTrue(book.sectionCount > 1)
                    val paragraphs: MutableList<String> = mutableListOf()
                    for (index in 0 until book.sectionCount) {
                        val blocks: List<TextBlock> = book.loadSection(index)
                        assertTrue(blocks.all { it is TextBlock.Paragraph })
                        for (block in blocks) {
                            val value: String = (block as TextBlock.Paragraph).text
                            assertFalse("BOM leaked into text", value.contains('\uFEFF'))
                            paragraphs.add(value)
                        }
                    }
                    assertEquals(listOf("Привет", "Мир", "Второй"), paragraphs)
                    book.close()
                }
            }
        }
    }

    @Test
    public fun `reads utf16 larger than 8kb buffer with bom and multiple sections`() {
        runBlocking {
            val expected: List<String> = (0 until 80).map { index: Int ->
                "Абзац $index: \u040A\u0A00 \uD83D\uDE00 " + "x".repeat(80)
            }
            val body: String = expected.joinToString(separator = "\r\n\r\n")
            val cases: List<Pair<TxtEncoding, ByteArray>> = listOf(
                TxtEncoding.UTF_16_LE to byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
                    body.toByteArray(Charsets.UTF_16LE),
                TxtEncoding.UTF_16_BE to byteArrayOf(0xFE.toByte(), 0xFF.toByte()) +
                    body.toByteArray(Charsets.UTF_16BE),
            )
            for ((encoding, bytes) in cases) {
                assertTrue(bytes.size > 8 * 1024)
                val book: Book = TxtOpener(encoding = encoding, sectionSizeBytes = 1024)
                    .open(BookSource.BytesSource(name = "large-utf16.txt", bytes = bytes))

                assertTrue(book.sectionCount > 4)
                assertTrue(book.toc.isEmpty())
                val paragraphs: MutableList<String> = mutableListOf()
                for (index in 0 until book.sectionCount) {
                    val blocks: List<TextBlock> = book.loadSection(index)
                    assertTrue(blocks.all { it is TextBlock.Paragraph })
                    for (block in blocks) {
                        val value: String = (block as TextBlock.Paragraph).text
                        assertFalse("BOM leaked into text", value.contains('\uFEFF'))
                        assertFalse("Invalid code unit", value.contains('\uFFFD'))
                        paragraphs.add(value)
                    }
                }
                assertEquals(expected, paragraphs)
                book.close()
            }
        }
    }

    @Test
    public fun `long single line stays one paragraph`() {
        runBlocking {
            val line: String = "a".repeat(40_000)
            val book: Book = TxtOpener(sectionSizeBytes = 4096).open(
                BookSource.BytesSource(name = "long-line.txt", bytes = line.toByteArray()),
            )

            assertEquals(1, book.sectionCount)
            val blocks: List<TextBlock> = book.loadSection(0)
            assertEquals(1, blocks.size)
            assertEquals(line, (blocks.single() as TextBlock.Paragraph).text)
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
                val book: Book = TxtOpener(sectionSizeBytes = 128).open(BookSource.FileSource(temp.toOkioPath()))
                assertTrue(book.sectionCount > 1)
                assertTrue(book.loadSection(book.sectionCount - 1).isNotEmpty())
                book.close()
            } finally {
                temp.delete()
            }
        }
    }

    @Test
    public fun `custom seekable source is read without full buffering`() {
        runBlocking {
            val bytes: ByteArray = fixture("large.txt")
            val source = ThrowingOpenSeekableSource(bytes)
            val book: Book = TxtOpener(sectionSizeBytes = 128).open(source)

            assertTrue(book.sectionCount > 1)
            assertTrue(book.loadSection(0).isNotEmpty())
        }
    }

    @Test
    public fun `custom stream-only source is read section by section`() {
        runBlocking {
            val bytes: ByteArray = fixture("large.txt")
            val source = StreamOnlyBookSource(bytes)
            val book: Book = TxtOpener(sectionSizeBytes = 128).open(source)

            assertTrue(book.sectionCount > 1)
            val paragraphs: List<String> = (0 until book.sectionCount).flatMap { index: Int ->
                book.loadSection(index).filterIsInstance<TextBlock.Paragraph>().map { it.text }
            }
            val expected: List<String> = String(bytes, Charsets.UTF_8)
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
            assertEquals(expected, paragraphs)
            assertTrue(source.openCount >= book.sectionCount)
        }
    }

    @Test
    public fun `cancelling open stops indexing large txt`() {
        runBlocking {
            val source = CancellingSeekableSource(size = 8L * 1024L * 1024L)
            val job = launch(start = CoroutineStart.LAZY, context = Dispatchers.Default) {
                val failure = runCatching {
                    TxtOpener(sectionSizeBytes = 64).open(source)
                }.exceptionOrNull()
                assertTrue(failure is CancellationException)
            }
            source.onFirstRead = { job.cancel() }
            job.start()
            job.join()
            assertTrue(source.cancelledDuringIndexing)
        }
    }

    private class ThrowingOpenSeekableSource(
        private val bytes: ByteArray,
    ) : SeekableBookSource {
        override val name: String = "seekable.txt"
        override val size: Long = bytes.size.toLong()

        override fun open(): Source = error("Sequential open must not be used for seekable sources")

        override fun openSeekable(): SeekableSource = BytesHandle(bytes)
    }

    private class BytesHandle(
        private val bytes: ByteArray,
    ) : SeekableSource {
        override val size: Long = bytes.size.toLong()

        override fun read(offset: Long, length: Int): ByteArray {
            val start = offset.toInt()
            if (start >= bytes.size) return ByteArray(0)
            return bytes.copyOfRange(start, minOf(start + length, bytes.size))
        }

        override fun close(): Unit = Unit
    }

    private class StreamOnlyBookSource(
        private val bytes: ByteArray,
    ) : BookSource {
        override val name: String = "stream.txt"
        var openCount: Int = 0

        override fun open(): Source {
            openCount++
            return object : Source {
                private var position: Int = 0
                private var closed: Boolean = false

                override fun read(sink: Buffer, byteCount: Long): Long {
                    check(!closed)
                    if (position >= bytes.size) return -1L
                    val count = minOf(byteCount, (bytes.size - position).toLong(), 1024L).toInt()
                    sink.write(bytes, position, count)
                    position += count
                    return count.toLong()
                }

                override fun timeout(): okio.Timeout = okio.Timeout.NONE

                override fun close() {
                    closed = true
                }
            }
        }
    }

    private class CancellingSeekableSource(
        override val size: Long,
    ) : SeekableBookSource {
        override val name: String = "cancel.txt"
        var onFirstRead: () -> Unit = {}
        var cancelledDuringIndexing: Boolean = false
        private var reads: Int = 0

        override fun open(): Source = error("Sequential open must not be used for seekable sources")

        override fun openSeekable(): SeekableSource = object : SeekableSource {
            override val size: Long = this@CancellingSeekableSource.size

            override fun read(offset: Long, length: Int): ByteArray {
                reads++
                if (reads == 1) onFirstRead()
                if (reads > 8) {
                    cancelledDuringIndexing = false
                    error("Indexer did not observe cancellation")
                }
                cancelledDuringIndexing = true
                val count = minOf(length.toLong(), size - offset).coerceAtLeast(0L).toInt()
                return ByteArray(count) { '\n'.code.toByte() }
            }

            override fun close(): Unit = Unit
        }
    }

    private fun fixture(name: String): ByteArray {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "Missing fixture: $name"
        }
        return stream.use { it.readBytes() }
    }
}
