package com.dev.composereader.text.fb2

import okio.Buffer
import okio.Source

/** Single-pass byte scanner locating `<binary>` payload ranges in an FB2 stream. */
internal object Fb2BinaryScanner {
    private const val CHUNK_SIZE: Int = 64 * 1024
    private const val MAX_TAG_BYTES: Int = 4096
    private val CLOSE_PATTERN: ByteArray = "</binary".encodeToByteArray()
    private val COMMENT_START: ByteArray = "<!--".encodeToByteArray()
    private val CDATA_START: ByteArray = "<![CDATA[".encodeToByteArray()

    fun scan(input: Source, checkCancelled: () -> Unit): Map<String, Fb2BinaryRange> {
        val ranges = LinkedHashMap<String, Fb2BinaryRange>()
        val chunk = ByteArray(CHUNK_SIZE)
        val buffer = Buffer()
        val tag = ByteArray(MAX_TAG_BYTES)
        var tagLength = 0
        var quote: Int = 0
        var mode: ScanMode = ScanMode.Text
        var payloadStart: Long = 0L
        var payloadId: String? = null
        var match: Int = 0
        var closeStart: Long = -1L
        var absolute: Long = 0L

        while (true) {
            val read: Int = input.read(buffer, CHUNK_SIZE.toLong()).toInt()
            if (read < 0) break
            buffer.read(chunk, 0, read)
            for (offset in 0 until read) {
                val byte: Int = chunk[offset].toInt() and 0xFF
                val position: Long = absolute
                absolute++

                when (mode) {
                    ScanMode.Text -> {
                        if (tagLength == 0) {
                            if (byte == '<'.code) {
                                tag[0] = byte.toByte()
                                tagLength = 1
                                quote = 0
                            }
                            continue
                        }
                        if (quote == 0 && byte == '<'.code) {
                            tag[0] = byte.toByte()
                            tagLength = 1
                            quote = 0
                            continue
                        }
                        if (tagLength >= tag.size) {
                            tagLength = 0
                            quote = 0
                            continue
                        }
                        tag[tagLength++] = byte.toByte()
                        if (quote == 0 && (byte == '"'.code || byte == '\''.code)) {
                            quote = byte
                            continue
                        }
                        if (quote != 0) {
                            if (byte == quote) quote = 0
                            continue
                        }
                        if (tagLength == COMMENT_START.size && startsWith(tag, tagLength, COMMENT_START)) {
                            mode = ScanMode.Comment
                            match = 0
                            tagLength = 0
                            continue
                        }
                        if (tagLength == CDATA_START.size && startsWith(tag, tagLength, CDATA_START)) {
                            mode = ScanMode.CData
                            match = 0
                            tagLength = 0
                            continue
                        }
                        if (byte == '>'.code) {
                            val text: String = tag.copyOf(tagLength).decodeToString()
                            val id: String? = binaryTagId(text)
                            if (id != null) {
                                payloadId = id
                                payloadStart = absolute
                                mode = ScanMode.Payload
                                match = 0
                            }
                            tagLength = 0
                            quote = 0
                        }
                    }

                    ScanMode.Comment -> {
                        if (byte == '-'.code) {
                            match = (match + 1).coerceAtMost(2)
                        } else if (byte == '>'.code && match == 2) {
                            mode = ScanMode.Text
                            match = 0
                            tagLength = 0
                        } else {
                            match = 0
                        }
                    }

                    ScanMode.CData -> {
                        if (byte == ']'.code) {
                            match = (match + 1).coerceAtMost(2)
                        } else if (byte == '>'.code && match == 2) {
                            mode = ScanMode.Text
                            match = 0
                            tagLength = 0
                        } else {
                            match = 0
                        }
                    }

                    ScanMode.Payload -> {
                        if (byte == CLOSE_PATTERN[match].toInt() and 0xFF) {
                            match++
                        } else {
                            match = if (byte == '<'.code) 1 else 0
                        }
                        if (match == CLOSE_PATTERN.size) {
                            closeStart = position - (CLOSE_PATTERN.size - 1)
                            mode = ScanMode.CloseTag
                        }
                    }

                    ScanMode.CloseTag -> {
                        when {
                            byte == '>'.code -> {
                                val id: String? = payloadId
                                val length: Long = closeStart - payloadStart
                                if (id != null && length in 0..Int.MAX_VALUE && !ranges.containsKey(id)) {
                                    ranges[id] = Fb2BinaryRange(offset = payloadStart, length = length.toInt())
                                }
                                payloadId = null
                                closeStart = -1L
                                mode = ScanMode.Text
                                match = 0
                                tagLength = 0
                            }
                            isWhitespace(byte) -> Unit
                            else -> {
                                // Not a real close tag; continue scanning payload.
                                mode = ScanMode.Payload
                                match = if (byte == '<'.code) 1 else 0
                            }
                        }
                    }
                }
            }
            checkCancelled()
        }
        return ranges
    }

    private fun startsWith(buffer: ByteArray, length: Int, expected: ByteArray): Boolean {
        if (length != expected.size) return false
        for (index in expected.indices) {
            if (buffer[index] != expected[index]) return false
        }
        return true
    }

    private fun binaryTagId(tag: String): String? {
        if (tag.endsWith("/>")) return null
        var index = 1
        val nameStart = index
        while (index < tag.length && !tag[index].isWhitespace() && tag[index] != '/' && tag[index] != '>') {
            index++
        }
        val name: String = tag.substring(nameStart, index).substringAfterLast(':')
        if (name != "binary") return null
        return readAttribute(tag, index, "id")
    }

    private fun readAttribute(tag: String, start: Int, wanted: String): String? {
        var index = start
        while (index < tag.length) {
            while (index < tag.length && (tag[index].isWhitespace() || tag[index] == '/')) index++
            if (index >= tag.length || tag[index] == '>') return null
            val nameStart = index
            while (index < tag.length && !tag[index].isWhitespace() &&
                tag[index] != '=' && tag[index] != '>' && tag[index] != '/'
            ) {
                index++
            }
            val name: String = tag.substring(nameStart, index).substringAfterLast(':')
            while (index < tag.length && tag[index].isWhitespace()) index++
            if (index < tag.length && tag[index] == '=') {
                index++
                while (index < tag.length && tag[index].isWhitespace()) index++
                if (index < tag.length && (tag[index] == '"' || tag[index] == '\'')) {
                    val quote: Char = tag[index++]
                    val valueStart = index
                    while (index < tag.length && tag[index] != quote) index++
                    val value: String = tag.substring(valueStart, index)
                    if (index < tag.length) index++
                    if (name == wanted) return value
                } else {
                    val valueStart = index
                    while (index < tag.length && !tag[index].isWhitespace() &&
                        tag[index] != '>' && tag[index] != '/'
                    ) {
                        index++
                    }
                    if (name == wanted) return tag.substring(valueStart, index)
                }
            } else if (name == wanted) {
                return ""
            }
        }
        return null
    }

    private fun isWhitespace(byte: Int): Boolean =
        byte == ' '.code || byte == '\t'.code || byte == '\n'.code || byte == '\r'.code

    private enum class ScanMode {
        Text,
        Comment,
        CData,
        Payload,
        CloseTag,
    }
}
