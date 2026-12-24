package com.dev.composereader.text.fb2.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.Reader

public class Fb2EntityReaderTest {

    @Test
    public fun `skips binary payload across arbitrary chunk boundaries`() {
        val payload = "QUJD".repeat(500)
        val xml = "<FictionBook><body><p>hello</p></body>" +
            "<binary id=\"c\" content-type=\"image/png\">$payload</binary></FictionBook>"
        val expected = "<FictionBook><body><p>hello</p></body>" +
            "<binary id=\"c\" content-type=\"image/png\"></binary></FictionBook>"

        for (step in 1..20) {
            assertEquals("chunk=$step", expected, streamFilter(xml, step, skipBinaries = true))
        }
    }

    @Test
    public fun `keeps binary payload when skipping is disabled`() {
        val xml = "<binary id=\"a\">QUJD</binary>"
        for (step in 1..8) {
            assertEquals("chunk=$step", xml, streamFilter(xml, step, skipBinaries = false))
        }
    }

    @Test
    public fun `expands supplementary refs split across chunks`() {
        val xml = "<p>&#x1F600; &#128512; &#1055; &amp;</p>"
        val expected = "<p>\uD83D\uDE00 \uD83D\uDE00 &#1055; &amp;</p>"
        for (step in 1..10) {
            assertEquals("chunk=$step", expected, streamFilter(xml, step, skipBinaries = true))
        }
    }

    @Test
    public fun `does not skip binary inside comments or cdata`() {
        val xml = "<!-- <binary>keep</binary> --><![CDATA[<binary>also keep</binary>]]>" +
            "<binary id=\"x\">DROP</binary><p>tail</p>"
        val expected = "<!-- <binary>keep</binary> --><![CDATA[<binary>also keep</binary>]]>" +
            "<binary id=\"x\"></binary><p>tail</p>"
        for (step in 3..12) {
            assertEquals("chunk=$step", expected, streamFilter(xml, step, skipBinaries = true))
        }
    }

    @Test
    public fun `split close tag is carried into binary state`() {
        val first = filterFb2Xml("<binary id=\"a\">QUJD</bin", eof = false, skipBinaries = true)
        assertTrue(first.inBinary)
        assertFalse(first.text.contains("QUJD"))
        assertTrue(first.text.endsWith("<binary id=\"a\">"))

        val second = filterFb2Xml(first.carry + "ary><p>ok</p>", eof = false, skipBinaries = true, inBinary = first.inBinary)
        assertFalse(second.inBinary)
        assertEquals("</binary><p>ok</p>", second.text)
    }

    @Test
    public fun `split start tag remains in carry`() {
        val first = filterFb2Xml("<p>text<bin", eof = false, skipBinaries = true)
        assertEquals("<p>text", first.text)
        assertEquals("<bin", first.carry)
        assertFalse(first.inBinary)

        val second = filterFb2Xml(first.carry + "ary id=\"x\">DATA</binary>", eof = false, skipBinaries = true)
        assertEquals("<binary id=\"x\"></binary>", second.text)
    }

    @Test
    public fun `unclosed binary at eof stays balanced`() {
        val result = filterFb2Xml("<binary id=\"a\">DATA", eof = true, skipBinaries = true)
        assertEquals("<binary id=\"a\"></binary>", result.text)
        assertEquals("", result.carry)
    }

    private fun streamFilter(input: String, step: Int, skipBinaries: Boolean): String {
        val source = object : Reader() {
            private var position: Int = 0

            override fun read(cbuf: CharArray, off: Int, len: Int): Int {
                if (position >= input.length) return -1
                val count: Int = minOf(len, step, input.length - position)
                for (index in 0 until count) {
                    cbuf[off + index] = input[position + index]
                }
                position += count
                return count
            }

            override fun close() {}
        }
        return Fb2EntityReader(source, skipBinaries).use { it.readText() }
    }
}
