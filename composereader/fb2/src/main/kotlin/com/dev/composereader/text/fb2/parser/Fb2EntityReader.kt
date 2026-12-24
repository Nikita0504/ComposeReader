package com.dev.composereader.text.fb2.parser

import java.io.Reader

/**
 * Streaming [Reader] that prepares FB2 XML for XmlPullParser:
 * - expands numeric character references above `0xFFFF` into UTF-16 surrogate pairs
 *   (KXmlParser truncates supplementary code points to a single `Char`);
 * - optionally skips `<binary>` payloads entirely, emitting a synthetic `</binary>`
 *   so the parser sees a balanced but empty element without allocating base64 strings.
 */
internal class Fb2EntityReader(
    source: Reader,
    private val skipBinaries: Boolean,
) : Reader() {

    private val source: Reader = source
    private val chunk = CharArray(CHUNK_SIZE)
    private var pending: String = ""
    private var pendingPosition: Int = 0
    private var carry: String = ""
    private var inBinary: Boolean = false

    override fun read(cbuf: CharArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        while (pendingPosition >= pending.length) {
            if (!fillNext()) return -1
        }
        val count: Int = minOf(len, pending.length - pendingPosition)
        for (index in 0 until count) {
            cbuf[off + index] = pending[pendingPosition + index]
        }
        pendingPosition += count
        return count
    }

    override fun close() {
        source.close()
    }

    private fun fillNext(): Boolean {
        while (true) {
            val read: Int = source.read(chunk, 0, chunk.size)
            val raw: String = carry + if (read > 0) String(chunk, 0, read) else ""
            val result: Fb2XmlChunk = filterFb2Xml(
                raw = raw,
                eof = read < 0,
                skipBinaries = skipBinaries,
                inBinary = inBinary,
            )
            pending = result.text
            carry = result.carry
            inBinary = result.inBinary
            pendingPosition = 0
            if (pending.isNotEmpty()) return true
            if (read < 0) return false
        }
    }

    private companion object {
        private const val CHUNK_SIZE: Int = 16 * 1024
    }
}
