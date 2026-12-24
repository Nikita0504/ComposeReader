package com.dev.composereader.text.txt

import java.nio.charset.Charset

/**
 * Builds byte-offset sections for TXT sources.
 *
 * Boundaries are placed on newline bytes so multi-byte UTF-8 and windows-1251 characters
 * are never split. A section prefers a blank-line boundary once [targetSize] bytes have
 * been accumulated, falls back to a single newline, and is hard-capped near [targetSize]
 * even inside one huge line. Multi-byte UTF-8 characters are never split at the hard cap.
 */
internal object TxtSectionIndexer {
    private const val BUFFER_SIZE: Int = 8 * 1024
    private const val MAX_CHAR_BYTES: Int = 4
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
     * Section boundaries prefer blank lines, then single newlines, and finally a
     * charset-safe hard cut so no section grows unbounded.
     */
    fun build(
        source: TxtSource,
        targetSize: Int,
        charset: Charset = Charsets.UTF_8,
    ): List<TxtSection> {
        require(targetSize > 0) { "sectionSizeBytes must be positive" }
        if (source.size == 0L) return listOf(TxtSection(offset = 0L, length = 0))
        val hardCap: Long = targetSize.toLong() + maxOf(targetSize.toLong() / 4L, 4L)

        val sections: MutableList<TxtSection> = mutableListOf()
        source.openSeeker().use { seeker: Seeker ->
            var sectionStart: Long = 0L
            while (sectionStart < source.size) {
                var readOffset: Long = sectionStart
                var pendingLineBreak: Long = -1L
                var sawLineBreak: Boolean = false
                var closeOffset: Long = -1L

                scanLoop@ while (readOffset < source.size && closeOffset < 0) {
                    val length: Int = minOf(BUFFER_SIZE.toLong(), source.size - readOffset).toInt()
                    val bytes: ByteArray = seeker.read(readOffset, length)
                    var index: Int = 0
                    var consumed: Int = length

                    while (index < bytes.size) {
                        val pos: Long = readOffset + index.toLong()
                        val sectionBytes: Long = pos - sectionStart
                        val hardCut: Boolean = sectionBytes >= hardCap ||
                            (!sawLineBreak && sectionBytes >= targetSize)
                        if (hardCut) {
                            if (pendingLineBreak > sectionStart) {
                                closeOffset = pendingLineBreak
                                break@scanLoop
                            }
                            if (isSafeBoundary(bytes[index], charset)) {
                                closeOffset = pos
                                break@scanLoop
                            }
                            if (sectionBytes >= hardCap + MAX_CHAR_BYTES) {
                                closeOffset = pos
                                break@scanLoop
                            }
                            index++
                            continue
                        }

                        if (bytes[index] != NEWLINE) {
                            index++
                            continue
                        }

                        val boundary: Boundary = boundaryOffset(
                            bytes = bytes,
                            newlineIndex = index,
                            scanOffset = readOffset,
                            sourceSize = source.size,
                        )
                        if (boundary !is FoundBoundary) {
                            consumed = index
                            break
                        }

                        val boundaryEnd: Long = boundary.offset
                        val sectionSize: Long = boundaryEnd - sectionStart
                        if (boundary.isParagraph && sectionSize >= targetSize) {
                            closeOffset = boundaryEnd
                            break@scanLoop
                        }
                        if (!boundary.isParagraph && sectionSize >= targetSize) {
                            pendingLineBreak = boundaryEnd
                        }
                        sawLineBreak = true
                        val nextIndex: Int = (boundaryEnd - readOffset).toInt()
                        if (nextIndex >= bytes.size) {
                            consumed = nextIndex
                            break
                        }
                        index = nextIndex
                    }

                    if (consumed == 0) consumed = 1
                    readOffset += consumed.toLong()

                    if (closeOffset < 0 && pendingLineBreak > sectionStart &&
                        readOffset - sectionStart >= hardCap
                    ) {
                        closeOffset = pendingLineBreak
                    }
                }

                if (closeOffset < 0) closeOffset = source.size
                if (closeOffset <= sectionStart) break
                sections.add(
                    TxtSection(
                        offset = sectionStart,
                        length = (closeOffset - sectionStart).toInt(),
                    ),
                )
                sectionStart = closeOffset
            }
        }

        return sections.ifEmpty { listOf(TxtSection(offset = 0L, length = source.size.toInt())) }
    }

    private fun isSafeBoundary(byte: Byte, charset: Charset): Boolean {
        if (charset != Charsets.UTF_8) return true
        return (byte.toInt() and 0xC0) != 0x80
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
