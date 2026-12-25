package com.dev.composereader.text.fb2.cache

import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextSpan
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.IOException

internal const val MAX_CACHE_STRING_BYTES: Int = 64 * 1024 * 1024

private const val TAG_PARAGRAPH: Int = 0
private const val TAG_HEADING: Int = 1
private const val TAG_IMAGE: Int = 2

internal fun encodeBlocks(blocks: List<TextBlock>): ByteArray {
    val buffer = Buffer()
    buffer.writeInt(blocks.size)
    for (block: TextBlock in blocks) when (block) {
        is TextBlock.Paragraph -> {
            buffer.writeByte(TAG_PARAGRAPH)
            buffer.writeString(block.text)
            buffer.writeInt(block.spans.size)
            for (span: TextSpan in block.spans) {
                buffer.writeInt(span.start)
                buffer.writeInt(span.end)
                buffer.writeString(span.type.name)
                buffer.writeNullable(span.href)
            }
        }
        is TextBlock.Heading -> {
            buffer.writeByte(TAG_HEADING)
            buffer.writeInt(block.level)
            buffer.writeString(block.text)
        }
        is TextBlock.Image -> {
            buffer.writeByte(TAG_IMAGE)
            buffer.writeString(block.ref)
            buffer.writeNullable(block.alt)
        }
    }
    return buffer.readByteArray()
}

internal fun decodeBlocks(bytes: ByteArray): List<TextBlock> {
    val input = Buffer().write(bytes)
    return List(size = input.readInt()) {
        when (input.readByte().toInt() and 0xFF) {
            TAG_PARAGRAPH -> {
                val text: String = input.readString()
                val spans: List<TextSpan> = List(size = input.readInt()) {
                    TextSpan(
                        start = input.readInt(),
                        end = input.readInt(),
                        type = SpanType.valueOf(input.readString()),
                        href = input.readNullable(),
                    )
                }
                TextBlock.Paragraph(text, spans)
            }
            TAG_HEADING -> TextBlock.Heading(level = input.readInt(), text = input.readString())
            TAG_IMAGE -> TextBlock.Image(ref = input.readString(), alt = input.readNullable())
            else -> throw IOException("Corrupt FB2 cache block")
        }
    }
}

internal fun BufferedSink.writeString(value: String) {
    val bytes: ByteArray = value.encodeToByteArray()
    require(bytes.size <= MAX_CACHE_STRING_BYTES) { "FB2 cache string is too large" }
    writeInt(bytes.size)
    write(bytes)
}

internal fun BufferedSink.writeNullable(value: String?) {
    writeByte(if (value != null) 1 else 0)
    if (value != null) writeString(value)
}

internal fun BufferedSource.readString(): String {
    val size: Int = readInt()
    require(size in 0..MAX_CACHE_STRING_BYTES) { "Corrupt FB2 cache string length" }
    return readByteArray(size.toLong()).decodeToString()
}

internal fun BufferedSource.readNullable(): String? = if (readByte().toInt() != 0) readString() else null
