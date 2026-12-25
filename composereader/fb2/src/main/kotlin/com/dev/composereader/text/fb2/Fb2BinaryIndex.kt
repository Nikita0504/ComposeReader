package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.SeekableBookSource
import kotlinx.coroutines.CancellationException
import okio.Buffer
import okio.ByteString.Companion.decodeBase64
import okio.Source
import okio.buffer

internal data class Fb2BinaryRange(
    val offset: Long,
    val length: Int,
)

/**
 * Maps FB2 binary ids to byte ranges in the original source so images can be read
 * without rescanning the whole document for every request.
 */
internal class Fb2BinaryIndex private constructor(
    private val ranges: Map<String, Fb2BinaryRange>,
    private val source: BookSource,
) {
    fun read(id: String): ByteArray? {
        val range: Fb2BinaryRange = ranges[id] ?: return null
        val bytes: ByteArray = readRange(range) ?: return null
        return runCatching { bytes.decodeToString().decodeBase64()?.toByteArray() }.getOrNull()
    }

    private fun readRange(range: Fb2BinaryRange): ByteArray? = try {
        when (source) {
            is BookSource.BytesSource -> {
                val start: Int = range.offset.toInt()
                val end: Int = start + range.length
                if (range.offset > Int.MAX_VALUE || start < 0 || end < start || end > source.bytes.size) {
                    null
                } else {
                    source.bytes.copyOfRange(start, end)
                }
            }
            is SeekableBookSource -> source.openSeekable().use { seekable ->
                if (range.offset + range.length > seekable.size) {
                    null
                } else {
                    val bytes = seekable.read(range.offset, range.length)
                    if (bytes.size == range.length) bytes else null
                }
            }
            else -> source.open().buffer().use { input ->
                input.skip(range.offset)
                input.readByteArray(range.length.toLong())
            }
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        null
    }

    internal companion object {
        private const val CHUNK_SIZE: Int = 64 * 1024

        /**
         * Builds the index with one sequential pass over [source]. Returns `null` when the
         * source uses a UTF-16 BOM (the caller falls back to XmlPullParser) or cannot be read.
         */
        fun build(source: BookSource, checkCancelled: () -> Unit = {}): Fb2BinaryIndex? {
            if (hasUtf16Bom(source)) return null
            val ranges: Map<String, Fb2BinaryRange> = try {
                source.open().buffer().use { input ->
                    Fb2BinaryScanner.scan(input, checkCancelled)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                return null
            }
            return Fb2BinaryIndex(ranges, source)
        }

        private fun hasUtf16Bom(source: BookSource): Boolean {
            val head: ByteArray = when (source) {
                is BookSource.BytesSource -> source.bytes.copyOfRange(0, minOf(3, source.bytes.size))
                is SeekableBookSource -> try {
                    source.openSeekable().use { seekable -> seekable.read(0L, 3) }
                } catch (error: Exception) {
                    return false
                }
                else -> try {
                    source.open().buffer().use { input ->
                        val bytes = ByteArray(3)
                        val count: Int = input.read(bytes).coerceAtLeast(0)
                        bytes.copyOfRange(0, count)
                    }
                } catch (error: Exception) {
                    return false
                }
            }
            return head.size >= 2 && (
                (head[0] == 0xFE.toByte() && head[1] == 0xFF.toByte()) ||
                    (head[0] == 0xFF.toByte() && head[1] == 0xFE.toByte())
                )
        }
    }
}
