package com.dev.composereader.text.fb2.parser

import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.ByteArrayInputStream
import java.nio.charset.Charset

public class Fb2ParserTest {

    private val newParser: PullParserFactory = { KXmlParser() }

    private fun parse(body: String, description: String = ""): ParsedFb2 =
        parseXml(
            """<?xml version="1.0" encoding="utf-8"?>
               <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
               <description>$description</description>$body</FictionBook>"""
        )

    private fun parseXml(xml: String, charset: Charset = Charsets.UTF_8): ParsedFb2 =
        Fb2Parser.parse(ByteArrayInputStream(xml.toByteArray(charset)), newParser)

    private fun Fb2Section.paragraphs(): List<TextBlock.Paragraph> =
        blocks.filterIsInstance<TextBlock.Paragraph>()

    @Test
    public fun `keeps space between inline tags`() {
        val p = parse("<body><section><p><strong>Hello</strong> <emphasis>world</emphasis></p></section></body>")
            .sections.single().paragraphs().single()
        assertEquals("Hello world", p.text)
        assertEquals(listOf(SpanType.Bold, SpanType.Italic), p.spans.map { it.type })
        assertEquals(0 to 5, p.spans[0].start to p.spans[0].end)
        assertEquals(6 to 11, p.spans[1].start to p.spans[1].end)
    }

    @Test
    public fun `nested sections keep document order`() {
        val parsed = parse(
            """<body><section><title><p>Part</p></title><p>intro</p>
               <section><title><p>Ch1</p></title><p>a</p></section></section></body>"""
        )
        assertEquals(listOf("Part", "Ch1"), parsed.sections.map { it.title })
    }

    @Test
    public fun `joins multi paragraph title with space`() {
        val parsed = parse("<body><section><title><p>Part</p><p>One</p></title><p>x</p></section></body>")
        assertEquals("Part One", parsed.sections.single().title)
    }

    @Test
    public fun `decodes entities including supplementary code points`() {
        val p = parse("<body><section><p>a &amp; b &lt;c&gt; &#x1F600; &#1055;</p></section></body>")
            .sections.single().paragraphs().single()
        assertEquals("a & b <c> \uD83D\uDE00 П", p.text)
    }

    @Test
    public fun `annotation does not leak into body text`() {
        val parsed = parse(
            body = "<body></body>",
            description = "<title-info><annotation><p>About</p></annotation></title-info>",
        )
        assertTrue(parsed.sections.isEmpty())
    }

    @Test
    public fun `reads poem verses subtitles and text author`() {
        val parsed = parse(
            "<body><section><subtitle>Sub</subtitle><poem><stanza><v>line1</v><v>line2</v></stanza><text-author>Poet</text-author></poem></section></body>"
        )
        assertEquals(listOf("Sub", "line1", "line2", "Poet"), parsed.sections.single().paragraphs().map { it.text })
    }

    @Test
    public fun `tolerates malformed and truncated xml`() {
        val parsed = parse("<body><section><p>ok</p><p>unclosed")
        assertTrue(parsed.sections.size <= 1)
        assertTrue(parsed.sections.firstOrNull()?.paragraphs()?.isNotEmpty() == true)
    }

    @Test
    public fun `parses image block without keeping binary`() {
        val parsed = parse(
            """<body><section><image l:href="#pic.png"/></section></body>
               <binary id="pic.png" content-type="image/png">aGVsbG8=</binary>"""
        )
        val image = parsed.sections.single().blocks.filterIsInstance<TextBlock.Image>().single()
        assertEquals("pic.png", image.ref)
        assertEquals("pic.png", image.alt)
    }

    @Test
    public fun `binary content is not kept in sections`() {
        val big = "A".repeat(5_000_000)
        val parsed = parseXml(
            """<FictionBook><body><section><p>ok</p></section></body>
               <binary id="x" content-type="image/png">$big</binary></FictionBook>"""
        )
        assertEquals(1, parsed.sections.size)
        assertEquals("ok", parsed.sections.single().paragraphs().single().text)
    }

    @Test
    public fun `reads binary by id with a second pass`() {
        val xml = """<FictionBook><body><section><image l:href="#a"/></section></body>
            <binary id="a" content-type="image/png">AAEC
            Aw==</binary></FictionBook>"""
        val bytes = Fb2Parser.readBinary(ByteArrayInputStream(xml.toByteArray()), id = "a", newParser = newParser)
        assertArrayEquals(byteArrayOf(0, 1, 2, 3), bytes)
    }

    @Test
    public fun `handles bom and declared windows-1251`() {
        val xml = """<?xml version="1.0" encoding="windows-1251"?>
            <FictionBook><body><section><title><p>Глава</p></title><p>Привет</p></section></body></FictionBook>"""
        assertEquals("Глава", parseXml(xml, Charset.forName("windows-1251")).sections.single().title)
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "<FictionBook/>".toByteArray()
        assertTrue(Fb2Parser.parse(ByteArrayInputStream(bom), newParser).sections.isEmpty())
    }

    @Test(expected = CancellationException::class)
    public fun `cancellation stops parsing`() {
        Fb2Parser.parse(
            ByteArrayInputStream("<FictionBook><body><section><p>x</p></section></body></FictionBook>".toByteArray()),
            newParser,
        ) { throw CancellationException() }
    }

    @Test
    public fun `keeps notes body sections after main content`() {
        val parsed = parse(
            """<body><section><title><p>Main</p></title><p>text</p></section></body>
               <body name="notes"><section><title><p>1</p></title><p>note</p></section></body>"""
        )
        assertEquals(listOf("Main", "1"), parsed.sections.map { it.title })
        assertEquals("note", parsed.sections.last().paragraphs().single().text)
    }

    @Test
    public fun `parses link href`() {
        val p = parse("""<body><section><p>see <a l:href="#n1">note</a></p></section></body>""")
            .sections.single().paragraphs().single()
        val link = p.spans.single()
        assertEquals(SpanType.Link, link.type)
        assertEquals("#n1", link.href)
        assertEquals("note", p.text.substring(link.start, link.end))
    }

    @Test
    public fun `captures cover image ref from description`() {
        val parsed = parse(
            body = "<body><section><p>text</p></section></body>",
            description = """<title-info><coverpage><image l:href="#cover.jpg"/></coverpage></title-info>"""
        )
        assertEquals("cover.jpg", parsed.metadata.coverImageRef)
    }

    @Test
    public fun `default section budget splits large flat section into small chunks`() {
        val body = (1..400).joinToString(separator = "") { "<p>${"x".repeat(100)}</p>" }
        val parsed = parse("<body>$body</body>")
        assertTrue(parsed.sections.size >= 10)
        assertTrue(parsed.sections.all { section ->
            section.blocks.sumOf { (it as TextBlock.Paragraph).text.length } <= DEFAULT_MAX_SECTION_CHARS + 100
        })
    }

    @Test
    public fun `parses inline image inside paragraph`() {
        val parsed = parse("""<body><section><p>before <image l:href="#i.png"/> after</p></section></body>""")
        val blocks = parsed.sections.single().blocks.filter { it !is TextBlock.Heading }
        assertEquals(3, blocks.size)
        assertEquals("before", (blocks[0] as TextBlock.Paragraph).text)
        assertEquals("i.png", (blocks[1] as TextBlock.Image).ref)
        assertEquals("after", (blocks[2] as TextBlock.Paragraph).text)
    }
}
