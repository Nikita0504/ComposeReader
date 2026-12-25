package com.dev.composereader.text.txt

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Test

public class TxtDecoderTest {

    @Test
    public fun `windows1251 decoding matches jvm charset for every byte`() {
        val allBytes: ByteArray = ByteArray(256) { index: Int -> (index and 0xFF).toByte() }

        val actual: String = decodeTxt(allBytes, TxtEncoding.Windows1251)
        val expected: String = String(allBytes, Charset.forName("windows-1251"))

        assertEquals(256, actual.length)
        assertEquals(expected, actual)
    }

    @Test
    public fun `utf8 decoding strips invalid sequences instead of throwing`() {
        val bytes: ByteArray = byteArrayOf(0x41, 0xFF.toByte(), 0x42)

        assertEquals("A\uFFFDB", decodeTxt(bytes, TxtEncoding.UTF_8))
    }

    @Test
    public fun `decodes utf16 le and be text including surrogate pairs`() {
        val text: String = "Привет\nМир\r\n\r\n\uD83D\uDE00"
        assertEquals(text, decodeTxt(text.toByteArray(Charsets.UTF_16LE), TxtEncoding.UTF_16_LE))
        assertEquals(text, decodeTxt(text.toByteArray(Charsets.UTF_16BE), TxtEncoding.UTF_16_BE))
    }

    @Test
    public fun `decodes boms to leading byte order mark`() {
        val le: ByteArray = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "A".toByteArray(Charsets.UTF_16LE)
        val be: ByteArray = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "A".toByteArray(Charsets.UTF_16BE)

        assertEquals("\uFEFFA", decodeTxt(le, TxtEncoding.UTF_16_LE))
        assertEquals("\uFEFFA", decodeTxt(be, TxtEncoding.UTF_16_BE))
    }

    @Test
    public fun `replaces unpaired surrogates with replacement character`() {
        val leHighOnly = byteArrayOf(0x00, 0xD8.toByte())
        val leLowOnly = byteArrayOf(0x00, 0xDC.toByte())
        val leHighThenLetter = byteArrayOf(0x00, 0xD8.toByte(), 0x41, 0x00)
        val beHighThenLetter = byteArrayOf(0xD8.toByte(), 0x00, 0x00, 0x41)

        assertEquals("\uFFFD", decodeTxt(leHighOnly, TxtEncoding.UTF_16_LE))
        assertEquals("\uFFFD", decodeTxt(leLowOnly, TxtEncoding.UTF_16_LE))
        assertEquals("\uFFFDA", decodeTxt(leHighThenLetter, TxtEncoding.UTF_16_LE))
        assertEquals("\uFFFDA", decodeTxt(beHighThenLetter, TxtEncoding.UTF_16_BE))
    }

    @Test
    public fun `replaces odd trailing byte with replacement character`() {
        val le = byteArrayOf(0x41, 0x00, 0x42)
        val be = byteArrayOf(0x00, 0x41, 0x42)

        assertEquals("A\uFFFD", decodeTxt(le, TxtEncoding.UTF_16_LE))
        assertEquals("A\uFFFD", decodeTxt(be, TxtEncoding.UTF_16_BE))
    }
}
