package com.dev.composereader.text.txt

import okio.BufferedSource
import okio.buffer

/**
 * Builds byte-offset sections for TXT sources.
 *
 * A section closes at the first line break after roughly [targetSize] bytes have been
 * collected, including a following blank line when it completes a paragraph. A physical
 * line is never split, so a single very long line can produce a section larger than
 * [targetSize]. Newline bytes are ASCII in UTF-8 and Windows-1251, so multi-byte
 * characters are never cut.
 */
internal object TxtSectionIndexer {
    private const val CHECK_INTERVAL: Int = 8 * 1024
    private const val LF: Byte = '\n'.code.toByte()
    private const val CR: Byte = '\r'.code.toByte()

    /**
     * Scans [source] and returns sections of roughly [targetSize] bytes.
     */
    fun build(
        source: TxtSource,
        targetSize: Int,
        checkCancelled: () -> Unit = {},
    ): List<TxtSection> {
        require(targetSize > 0) { "sectionSizeBytes must be positive" }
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

                if (byte != LF || position - sectionStart < targetSize.toLong()) continue

                val extra: Int = paragraphBreakLength(input)
                if (extra > 0) {
                    input.skip(extra.toLong())
                    position += extra.toLong()
                }
                sections.add(
                    TxtSection(
                        offset = sectionStart,
                        length = (position - sectionStart).toInt(),
                    ),
                )
                sectionStart = position
                sinceCheck = 0
                checkCancelled()
            }
            checkCancelled()
            if (position > sectionStart) {
                sections.add(
                    TxtSection(
                        offset = sectionStart,
                        length = (position - sectionStart).toInt(),
                    ),
                )
            }
        }

        return sections.ifEmpty { listOf(TxtSection(offset = 0L, length = 0)) }
    }

    private fun paragraphBreakLength(input: BufferedSource): Int {
        if (!input.request(1L)) return 0
        val first: Byte = input.buffer[0]
        if (first == LF) return 1
        if (first != CR || !input.request(2L)) return 0
        return if (input.buffer[1] == LF) 2 else 0
    }
}
