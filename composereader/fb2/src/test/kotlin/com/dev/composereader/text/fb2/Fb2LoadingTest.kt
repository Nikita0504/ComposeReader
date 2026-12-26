package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.TextBlock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okio.Source
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

public class Fb2LoadingTest {
    @get:Rule
    public val tmp = TemporaryFolder()

    private val xml = buildString {
        append("<FictionBook><body>")
        repeat(150) { append("<section><p>row$it</p></section>") }
        append("</body></FictionBook>")
    }

    @Test
    public fun uncachedBookReadsDistantSectionsInWindows(): Unit = runBlocking {
        var opens = 0
        val source = object : BookSource {
            override val name = "test.fb2"
            override fun open(): Source {
                opens++
                return Buffer().writeUtf8(xml)
            }
        }
        Fb2Opener().open(source).use { book ->
            assertEquals(150, book.sectionCount)
            for (i in listOf(0, 130, 131)) {
                assertEquals(listOf(TextBlock.Paragraph("row$i")), book.loadSection(i))
            }
            assertEquals(2, opens)
        }
    }

    @Test
    public fun simultaneousOpenAndTruncatedCacheRecovery(): Unit = runBlocking {
        val root = tmp.newFolder().toOkioPath()
        val key = Fb2CacheKey("test", 1, 1)
        val source = BookSource.BytesSource(xml.encodeToByteArray(), "test.fb2")
        suspend fun checkBook() {
            Fb2Opener(root) { key }.open(source).use { book ->
                assertEquals(listOf(TextBlock.Paragraph("row149")), book.loadSection(149))
            }
        }
        List(6) { async { checkBook() } }.awaitAll()
        FileSystem.SYSTEM.sink(root.resolve(key.dirName).resolve("sections.bin")).close()
        checkBook()
    }
}
