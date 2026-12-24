package com.dev.composereader.text.fb2.cache

import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextSpan
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

internal const val MAX_CACHE_STRING_BYTES: Int = 64 * 1024 * 1024

private const val TAG_PARAGRAPH: Int = 0
private const val TAG_HEADING: Int = 1
private const val TAG_IMAGE: Int = 2

internal fun encodeBlocks(blocks: List<TextBlock>): ByteArray {
    val bos = ByteArrayOutputStream()
    DataOutputStream(bos).use { out ->
        out.writeInt(blocks.size)
        for (block: TextBlock in blocks) when (block) {
            is TextBlock.Paragraph -> {
                out.writeByte(TAG_PARAGRAPH)
                out.writeString(block.text)
                out.writeInt(block.spans.size)
                for (span: TextSpan in block.spans) {
                    out.writeInt(span.start)
                    out.writeInt(span.end)
                    out.writeString(span.type.name)
                    out.writeNullable(span.href)
                }
            }
            is TextBlock.Heading -> {
                out.writeByte(TAG_HEADING)
                out.writeInt(block.level)
                out.writeString(block.text)
            }
            is TextBlock.Image -> {
                out.writeByte(TAG_IMAGE)
                out.writeString(block.ref)
                out.writeNullable(block.alt)
            }
        }
    }
    return bos.toByteArray()
}

internal fun decodeBlocks(bytes: ByteArray): List<TextBlock> =
    DataInputStream(ByteArrayInputStream(bytes)).use { inp ->
        List(size = inp.readInt()) {
            when (inp.readByte().toInt()) {
                TAG_PARAGRAPH -> {
                    val text: String = inp.readString()
                    val spans: List<TextSpan> = List(size = inp.readInt()) {
                        TextSpan(
                            start = inp.readInt(),
                            end = inp.readInt(),
                            type = SpanType.valueOf(inp.readString()),
                            href = inp.readNullable(),
                        )
                    }
                    TextBlock.Paragraph(text, spans)
                }
                TAG_HEADING -> TextBlock.Heading(level = inp.readInt(), text = inp.readString())
                TAG_IMAGE -> TextBlock.Image(ref = inp.readString(), alt = inp.readNullable())
                else -> throw IOException("Corrupt FB2 cache block")
            }
        }
    }

internal fun DataOutputStream.writeString(value: String) {
    val bytes: ByteArray = value.toByteArray(Charsets.UTF_8)
    require(bytes.size <= MAX_CACHE_STRING_BYTES) { "FB2 cache string is too large" }
    writeInt(bytes.size)
    write(bytes)
}

internal fun DataOutputStream.writeNullable(value: String?) {
    writeBoolean(value != null)
    if (value != null) writeString(value)
}

internal fun DataInputStream.readString(): String {
    val size: Int = readInt()
    require(size in 0..MAX_CACHE_STRING_BYTES) { "Corrupt FB2 cache string length" }
    val bytes = ByteArray(size)
    readFully(bytes)
    return String(bytes, Charsets.UTF_8)
}

internal fun DataInputStream.readNullable(): String? = if (readBoolean()) readString() else null
