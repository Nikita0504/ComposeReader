package com.dev.composereader.text.txt

import okio.BufferedSource
import okio.buffer

/**
 * Builds byte-offset sections for TXT sources.
 *
 * A section closes at the first line break after roughly [targetSize] bytes have been
 * collected, including a following blank line when it completes a paragraph. A physical
 * line is never split, so a single very long line can produce a section larger than
 * [targetSize].
 *
 * Line breaks are searched according to [encoding]: raw ASCII newline bytes for UTF-8
 * and Windows-1251, and two-byte code units for UTF-16LE/UTF-16BE. UTF-16 boundaries are
 * aligned to code units, so characters and surrogate pairs are never cut.
 */
internal object TxtSectionIndexer {
    private const val CHECK_INTERVAL: Int = 8 * 1024
    private const val LF_BYTE: Byte = '\n'.code.toByte()
    private const val CR_BYTE: Byte = '\r'.code.toByte()
    private const val LF_UNIT: Int = 0x0A
    private const val CR_UNIT: Int = 0x0D

    /**
     * Scans [source] and returns sections of roughly [targetSize] bytes.
     */
    fun build(
        source: TxtSource,
        targetSize: Int,
        encoding: TxtEncoding = TxtEncoding.UTF_8,
        checkCancelled: () -> Unit = {},
    ): List<TxtSection> {
        require(targetSize > 0) { "sectionSizeBytes must be positive" }
        val sections: List<TxtSection> = when (encoding) {
            TxtEncoding.UTF_16_LE -> buildUtf16(source, targetSize, littleEndian = true, checkCancelled)
            TxtEncoding.UTF_16_BE -> buildUtf16(source, targetSize, littleEndian = false, checkCancelled)
            TxtEncoding.UTF_8, TxtEncoding.Windows1251 -> buildSingleByte(source, targetSize, checkCancelled)
        }
        return sections.ifEmpty { listOf(TxtSection(offset = 0L, length = 0)) }
    }

    private fun buildSingleByte(
        source: TxtSource,
        targetSize: Int,
        checkCancelled: () -> Unit,
    ): List<TxtSection> {
        val sections: MutableList<TxtSection> = mutableListOf()
        source.open(0L).buffer().use { input: BufferedSource ->
            var sectionStart: Long = 0L
            var position: Long = 0L
            var sinceCheck: Int = 0

            while (!input.exhausted()) {
                val byte: Byte = input.readByte()
                position++
                sinceCheck++
                if (sinceCheck >= CHECK_INTERVAL) {
                    sinceCheck = 0
                    checkCancelled()
                }

                if (byte != LF_BYTE || position - sectionStart < targetSize.toLong()) continue

                val extra: Int = paragraphBreakLength(input)
                if (extra > 0) {
                    input.skip(extra.toLong())
                    position += extra.toLong()
                }
                sections.add(TxtSection(offset = sectionStart, length = (position - sectionStart).toInt()))
                sectionStart = position
                sinceCheck = 0
                checkCancelled()
            }
            checkCancelled()
            if (position > sectionStart) {
                sections.add(TxtSection(offset = sectionStart, length = (position - sectionStart).toInt()))
            }
        }
        return sections
    }

    private fun buildUtf16(
        source: TxtSource,
        targetSize: Int,
        littleEndian: Boolean,
        checkCancelled: () -> Unit,
    ): List<TxtSection> {
        val sections: MutableList<TxtSection> = mutableListOf()
        source.open(0L).buffer().use { input: BufferedSource ->
            var sectionStart: Long = 0L
            var position: Long = 0L
            var sinceCheck: Int = 0

            while (!input.exhausted()) {
                if (!input.request(2L)) {
                    input.readByte()
                    position++
                    sinceCheck++
                    if (sinceCheck >= CHECK_INTERVAL) {
                        sinceCheck = 0
                        checkCancelled()
                    }
                    continue
                }

                val first: Byte = input.readByte()
                val second: Byte = input.readByte()
                position += 2
                sinceCheck += 2
                if (sinceCheck >= CHECK_INTERVAL) {
                    sinceCheck = 0
                    checkCancelled()
                }

                val unit: Int = utf16CodeUnit(first, second, littleEndian)
                if (unit != LF_UNIT || position - sectionStart < targetSize.toLong()) continue

                val extra: Int = utf16ParagraphBreakLength(input, littleEndian)
                if (extra > 0) {
                    input.skip(extra.toLong())
                    position += extra.toLong()
                }
                sections.add(TxtSection(offset = sectionStart, length = (position - sectionStart).toInt()))
                sectionStart = position
                sinceCheck = 0
                checkCancelled()
            }
            checkCancelled()
            if (position > sectionStart) {
                sections.add(TxtSection(offset = sectionStart, length = (position - sectionStart).toInt()))
            }
        }
        return sections
    }

    private fun paragraphBreakLength(input: BufferedSource): Int {
        if (!input.request(1L)) return 0
        val first: Byte = input.buffer[0]
        if (first == LF_BYTE) return 1
        if (first != CR_BYTE || !input.request(2L)) return 0
        return if (input.buffer[1] == LF_BYTE) 2 else 0
    }

    private fun utf16ParagraphBreakLength(input: BufferedSource, littleEndian: Boolean): Int {
        if (!input.request(2L)) return 0
        val first: Int = utf16CodeUnit(input.buffer[0], input.buffer[1], littleEndian)
        if (first == LF_UNIT) return 2
        if (first != CR_UNIT || !input.request(4L)) return 0
        val second: Int = utf16CodeUnit(input.buffer[2], input.buffer[3], littleEndian)
        return if (second == LF_UNIT) 4 else 0
    }

    private fun utf16CodeUnit(first: Byte, second: Byte, littleEndian: Boolean): Int {
        val a: Int = first.toInt() and 0xFF
        val b: Int = second.toInt() and 0xFF
        return if (littleEndian) (b shl 8) or a else (a shl 8) or b
    }
}
