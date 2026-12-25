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
}
