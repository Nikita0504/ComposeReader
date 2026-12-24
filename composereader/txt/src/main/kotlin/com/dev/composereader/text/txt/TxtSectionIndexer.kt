package com.dev.composereader.text.txt

/**
 * Builds byte-offset sections for TXT sources.
 *
 * Boundaries are placed only on newline bytes so multi-byte UTF-8 and windows-1251
 * characters are never split. A section is closed only on a blank-line boundary
 * ([`\n\n`] or [`\r\n\r\n`]) once [targetSize] bytes have been accumulated. If the
 * file contains no blank lines, it remains a single section.
 */
internal object TxtSectionIndexer {
    private const val BUFFER_SIZE: Int = 8 * 1024
    private val NEWLINE: Byte = '\n'.code.toByte()
    private val CARRIAGE: Byte = '\r'.code.toByte()

    /**
     * Result of [boundaryOffset]. [NoBoundary] means the boundary cannot be decided
     * yet (need more bytes from the next read).
     */
    private sealed interface Boundary {
        val offset: Long
        val isParagraph: Boolean
    }

    private object NoBoundary : Boundary {
        override val offset: Long get() = -1L
        override val isParagraph: Boolean get() = false
    }

    private data class FoundBoundary(
        override val offset: Long,
        override val isParagraph: Boolean,
    ) : Boundary

    /**
     * Scans [source] and returns sections of roughly [targetSize] bytes.
     * Section boundaries are placed only on blank lines.
     */
    fun build(source: TxtSource, targetSize: Int): List<TxtSection> {
        require(targetSize > 0) { "sectionSizeBytes must be positive" }
        if (source.size == 0L) return listOf(TxtSection(offset = 0L, length = 0))

        val sections: MutableList<TxtSection> = mutableListOf()
        source.openSeeker().use { seeker: Seeker ->
            var scanOffset: Long = 0L
            var sectionStart: Long = 0L

            while (scanOffset < source.size) {
                val length: Int = minOf(BUFFER_SIZE.toLong(), source.size - scanOffset).toInt()
                val bytes: ByteArray = seeker.read(scanOffset, length)
                var index: Int = 0
                var consumed: Int = length

                while (index < bytes.size) {
                    if (bytes[index] != NEWLINE) {
                        index++
                        continue
                    }

                    val boundary: Boundary = boundaryOffset(
                        bytes = bytes,
                        newlineIndex = index,
                        scanOffset = scanOffset,
                        sourceSize = source.size,
                    )

                    if (boundary !is FoundBoundary) {
                        consumed = index
                        break
                    }

                    // Close the section only on a blank-line boundary once the
                    // target size is reached. A lone \n does not split a section,
                    // even if targetSize has already been exceeded.
                    if (boundary.isParagraph && boundary.offset - sectionStart >= targetSize) {
                        sections.add(
                            TxtSection(
                                offset = sectionStart,
                                length = (boundary.offset - sectionStart).toInt(),
                            ),
                        )
                        sectionStart = boundary.offset
                    }
                    index = (boundary.offset - scanOffset).toInt()
                }

                if (consumed == 0) consumed = 1
                scanOffset += consumed.toLong()
            }

            if (sectionStart < source.size) {
                sections.add(
                    TxtSection(
                        offset = sectionStart,
                        length = (source.size - sectionStart).toInt(),
                    ),
                )
            }
        }

        return sections.ifEmpty { listOf(TxtSection(offset = 0L, length = source.size.toInt())) }
    }

    private fun boundaryOffset(
        bytes: ByteArray,
        newlineIndex: Int,
        scanOffset: Long,
        sourceSize: Long,
    ): Boundary {
        val afterNewline: Long = scanOffset + newlineIndex.toLong() + 1L

        if (newlineIndex + 1 < bytes.size) {
            if (bytes[newlineIndex + 1] == NEWLINE) {
                // \n\n — blank line (Unix style)
                return FoundBoundary(afterNewline + 1L, isParagraph = true)
            }
            if (bytes[newlineIndex + 1] == CARRIAGE) {
                return if (newlineIndex + 2 < bytes.size && bytes[newlineIndex + 2] == NEWLINE) {
                    // \n\r\n — blank line (Windows \r\n\r\n seen as \n after \r)
                    FoundBoundary(afterNewline + 2L, isParagraph = true)
                } else if (afterNewline + 2L <= sourceSize) {
                    // \n\r but the next byte is not yet available — wait for next read
                    NoBoundary
                } else {
                    // End of file right after \n\r
                    FoundBoundary(afterNewline, isParagraph = false)
                }
            }
            return FoundBoundary(afterNewline, isParagraph = false)
        }

        if (afterNewline >= sourceSize) return FoundBoundary(sourceSize, isParagraph = false)
        return NoBoundary
    }
}
