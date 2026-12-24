package com.dev.composereader.text.fb2

import com.dev.composereader.core.model.BookSource
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.Base64
import kotlinx.coroutines.CancellationException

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
        return runCatching { Base64.getMimeDecoder().decode(bytes) }.getOrNull()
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
            is BookSource.FileSource -> RandomAccessFile(source.file, "r").use { file ->
                if (range.offset + range.length > file.length()) return null
                val bytes = ByteArray(range.length)
                file.seek(range.offset)
                file.readFully(bytes)
                bytes
            }
            else -> source.open().use { stream ->
                skipFully(stream, range.offset)
                readFully(stream, range.length)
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
                source.open().use { stream ->
                    Fb2BinaryScanner.scan(BufferedInputStream(stream, CHUNK_SIZE), checkCancelled)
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
                is BookSource.FileSource -> try {
                    RandomAccessFile(source.file, "r").use { file ->
                        val bytes = ByteArray(minOf(3, file.length().toInt()))
                        file.readFully(bytes)
                        bytes
                    }
                } catch (error: Exception) {
                    return false
                }
                else -> try {
                    source.open().use { stream ->
                        val buffer = ByteArray(3)
                        val count: Int = stream.read(buffer).coerceAtLeast(0)
                        buffer.copyOfRange(0, count)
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

        private fun skipFully(stream: InputStream, count: Long) {
            var remaining: Long = count
            while (remaining > 0) {
                val skipped: Long = stream.skip(remaining)
                if (skipped > 0) {
                    remaining -= skipped
                } else {
                    if (stream.read() < 0) return
                    remaining--
                }
            }
        }

        private fun readFully(stream: InputStream, length: Int): ByteArray? {
            val bytes = ByteArray(length)
            var offset = 0
            while (offset < length) {
                val read: Int = stream.read(bytes, offset, length - offset)
                if (read < 0) return null
                offset += read
            }
            return bytes
        }
    }
}
