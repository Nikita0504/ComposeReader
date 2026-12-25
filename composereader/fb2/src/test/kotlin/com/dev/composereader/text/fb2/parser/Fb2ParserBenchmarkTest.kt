package com.dev.composereader.text.fb2.parser

import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.text.fb2.Fb2Opener
import com.dev.composereader.text.fb2.defaultCacheKey
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okio.Source
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.kxml2.io.KXmlParser
import java.io.File

/**
 * Throughput check for the FB2 parser.
 *
 * Drop a real book into src/test/resources/fixtures/benchmark.fb2 to measure it instead
 * of the generated payload. Run with:
 * ./gradlew :composereader:fb2:test --tests "*Fb2ParserBenchmarkTest" --rerun-tasks --info
 */
public class Fb2ParserBenchmarkTest {

    @get:Rule
    public val tmp: TemporaryFolder = TemporaryFolder()

    private val newParser: PullParserFactory = { KXmlParser() }

    @Test
    public fun `measure parse throughput`() {
        val fixture: File? = File("src/test/resources/fixtures/benchmark.fb2").takeIf { it.isFile }
        val synthetic: ByteArray? = if (fixture == null) syntheticBook() else null
        val size: Long = fixture?.length() ?: checkNotNull(synthetic).size.toLong()
        val open: () -> Source = {
            fixture?.let { FileSystem.SYSTEM.source(it.toOkioPath()) } ?: Buffer().write(checkNotNull(synthetic))
        }

        val usedBefore: Long = usedHeap()
        val elapsed: Long = measureTimeMillis {
            open().use { stream ->
                val parsed: ParsedFb2 = Fb2Parser.parse(stream, newParser)
                assertTrue(parsed.sections.isNotEmpty())
                val images: Int = parsed.sections.sumOf { section ->
                    section.blocks.count { it is TextBlock.Image }
                }
                println(
                    "FB2_BENCHMARK size=$size bytes, sections=${parsed.sections.size}, " +
                        "blocks=${parsed.sections.sumOf { it.blocks.size }}, images=$images"
                )
            }
        }
        val usedAfter: Long = usedHeap()

        println("FB2_BENCHMARK size=$size bytes, elapsed=$elapsed ms, heapDelta=${usedAfter - usedBefore} bytes")

        if (fixture != null) {
            val firstImage: TextBlock.Image? = open().use { stream ->
                Fb2Parser.parse(stream, newParser).sections.firstNotNullOfOrNull { section ->
                    section.blocks.firstNotNullOfOrNull { it as? TextBlock.Image }
                }
            }
            if (firstImage != null) {
                val imageStart: Long = System.nanoTime()
                val bytes: ByteArray? = open().use { stream ->
                    Fb2Parser.readBinary(stream, id = firstImage.ref, newParser = newParser)
                }
                val imageElapsed: Long = (System.nanoTime() - imageStart) / 1_000_000
                println("FB2_BENCHMARK image=${firstImage.ref} size=${bytes?.size} bytes, elapsed=$imageElapsed ms")
                assertTrue(bytes != null && bytes.isNotEmpty())
            }

            runBlocking {
                val cacheRoot: File = tmp.newFolder("cache")
                val opener = Fb2Opener(cacheRoot = cacheRoot.toOkioPath(), cacheKeyOf = ::defaultCacheKey)
                val source = BookSource.FileSource(fixture.toOkioPath())
                val cacheFirstStart: Long = System.nanoTime()
                val firstBook = opener.open(source)
                val cacheFirstElapsed: Long = (System.nanoTime() - cacheFirstStart) / 1_000_000
                assertTrue(firstBook.loadSection(0).isNotEmpty())
                firstBook.close()

                val cacheReopenStart: Long = System.nanoTime()
                val reopened = opener.open(source)
                val cacheReopenElapsed: Long = (System.nanoTime() - cacheReopenStart) / 1_000_000
                assertTrue(reopened.loadSection(0).isNotEmpty())
                val cachedBytes: Long = cacheRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                println(
                    "FB2_CACHE firstOpen=$cacheFirstElapsed ms, reopen=$cacheReopenElapsed ms, " +
                        "sections=${reopened.sectionCount}, cacheBytes=$cachedBytes"
                )
                reopened.close()
            }
        }
    }

    @Test
    public fun `large binary is skipped during parse`() {
        val big = "A".repeat(5_000_000)
        val xml = """<?xml version="1.0" encoding="utf-8"?>
            <FictionBook><body><section><p>ok</p></section></body>
            <binary id="x" content-type="image/png">$big</binary></FictionBook>"""
        val parsed: ParsedFb2 = Fb2Parser.parse(Buffer().write(xml.toByteArray(Charsets.UTF_8)), newParser)
        assertTrue(parsed.sections.size == 1)
    }

    private fun syntheticBook(): ByteArray {
        val body = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?><FictionBook>")
        body.append("<description><title-info><book-title>Benchmark</book-title></title-info></description><body>")
        repeat(400) { i ->
            body.append("<section><title><p>Chapter $i</p></title>")
            repeat(20) { j ->
                body.append("<p>Paragraph $i.$j with <strong>bold</strong> and <emphasis>italic</emphasis> text &amp; entities.</p>")
            }
            body.append("</section>")
        }
        body.append("</body>")
        body.append("<binary id=\"cover\" content-type=\"image/jpeg\">")
        body.append("A".repeat(8_000_000))
        body.append("</binary></FictionBook>")
        return body.toString().toByteArray(Charsets.UTF_8)
    }

    private fun usedHeap(): Long = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }

    private inline fun measureTimeMillis(block: () -> Unit): Long {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000
    }
}
