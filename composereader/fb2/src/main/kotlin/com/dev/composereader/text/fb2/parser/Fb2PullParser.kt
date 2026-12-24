package com.dev.composereader.text.fb2.parser

import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextSpan
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.Reader
import java.nio.charset.Charset

private val ENCODING: Regex = Regex("""encoding\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

internal fun openFb2Reader(input: InputStream, skipBinaries: Boolean = false): Reader {
    val stream = BufferedInputStream(input, 64 * 1024)
    stream.mark(512)
    val head = ByteArray(512)
    val count = stream.read(head).coerceAtLeast(0)
    stream.reset()

    var skip = 0
    var charset: Charset? = null
    when {
        count >= 3 && head[0] == 0xEF.toByte() && head[1] == 0xBB.toByte() && head[2] == 0xBF.toByte() -> {
            skip = 3
            charset = Charsets.UTF_8
        }
        count >= 2 && head[0] == 0xFE.toByte() && head[1] == 0xFF.toByte() -> {
            skip = 2
            charset = Charsets.UTF_16BE
        }
        count >= 2 && head[0] == 0xFF.toByte() && head[1] == 0xFE.toByte() -> {
            skip = 2
            charset = Charsets.UTF_16LE
        }
    }
    if (charset == null) {
        val declared: String? = ENCODING.find(String(head, 0, count, Charsets.ISO_8859_1))?.groupValues?.get(1)
        charset = declared?.let { runCatching { Charset.forName(it) }.getOrNull() } ?: Charsets.UTF_8
    }
    if (skip > 0) stream.skip(skip.toLong())
    return Fb2EntityReader(InputStreamReader(stream, charset), skipBinaries = skipBinaries)
}

/**
 * Best-effort tolerance for broken FB2 files found in the wild: a structural XML error
 * stops parsing and returns whatever sections were read so far.
 */
internal fun XmlPullParser.nextTolerant(): Int = try {
    next()
} catch (error: XmlPullParserException) {
    XmlPullParser.END_DOCUMENT
}

internal fun XmlPullParser.localName(): String = name.substringAfterLast(':')

internal fun XmlPullParser.attr(local: String): String? {
    for (index in 0 until attributeCount) {
        if (getAttributeName(index).substringAfterLast(':') == local) return getAttributeValue(index)
    }
    return null
}

internal fun XmlPullParser.hrefAttribute(): String? = attr("href")?.removePrefix("#")?.ifEmpty { null }

internal fun XmlPullParser.skipElement() {
    var depth = 1
    while (depth > 0) {
        when (nextTolerant()) {
            XmlPullParser.START_TAG -> depth++
            XmlPullParser.END_TAG -> depth--
            XmlPullParser.END_DOCUMENT -> return
        }
    }
}

/** Reads element text, separating nested paragraphs with a space. */
internal fun XmlPullParser.readText(): String {
    val out = StringBuilder()
    var depth = 1
    while (depth > 0) {
        when (nextTolerant()) {
            XmlPullParser.START_TAG -> depth++
            XmlPullParser.END_TAG -> {
                depth--
                if (depth > 0 && localName() == "p") out.append(' ')
            }
            XmlPullParser.TEXT, XmlPullParser.CDSECT -> out.appendCollapsed(text.orEmpty())
            XmlPullParser.END_DOCUMENT -> depth = 0
        }
    }
    return out.toString().trim()
}

/** Reads paragraph content, splitting it on inline [TextBlock.Image] occurrences. */
internal fun XmlPullParser.readParagraphBlocks(spanTypes: Map<String, SpanType>): List<TextBlock> {
    val result: MutableList<TextBlock> = mutableListOf()
    val out = StringBuilder()
    val spans: MutableList<TextSpan> = mutableListOf()
    val opened: ArrayDeque<OpenTag> = ArrayDeque()
    var depth = 1

    fun flush() {
        val (trimmed, adjusted) = trimWithSpans(out.toString(), spans)
        if (trimmed.isNotBlank()) result.add(TextBlock.Paragraph(trimmed, adjusted))
        out.clear()
        spans.clear()
        opened.clear()
    }

    while (depth > 0) {
        when (nextTolerant()) {
            XmlPullParser.START_TAG -> {
                val tagName: String = localName()
                if (tagName == "image") {
                    val ref: String? = hrefAttribute()
                    if (ref != null) {
                        flush()
                        result.add(TextBlock.Image(ref = ref, alt = ref))
                    }
                    skipElement()
                } else {
                    depth++
                    opened.addLast(OpenTag(name = tagName, start = out.length, href = attr("href")))
                }
            }

            XmlPullParser.END_TAG -> {
                depth--
                val tag: OpenTag? = opened.removeLastOrNull()
                val type: SpanType? = tag?.let { spanTypes[it.name] }
                if (tag != null && type != null && out.length > tag.start) {
                    spans.add(TextSpan(start = tag.start, end = out.length, type = type, href = tag.href))
                }
            }

            XmlPullParser.TEXT, XmlPullParser.CDSECT -> out.appendCollapsed(text.orEmpty())
            XmlPullParser.END_DOCUMENT -> depth = 0
        }
    }

    flush()
    return result
}

private data class OpenTag(
    val name: String,
    val start: Int,
    val href: String?,
)

private fun StringBuilder.appendCollapsed(value: String) {
    for (ch: Char in value) {
        if (ch.isWhitespace()) {
            if (isNotEmpty() && this[length - 1] != ' ') append(' ')
        } else {
            append(ch)
        }
    }
}

private fun trimWithSpans(raw: String, spans: List<TextSpan>): Pair<String, List<TextSpan>> {
    val first: Int = raw.indexOfFirst { !it.isWhitespace() }
    if (first < 0) return "" to emptyList()
    val last: Int = raw.indexOfLast { !it.isWhitespace() }
    val trimmed: String = raw.substring(first, last + 1)
    val adjusted: List<TextSpan> = spans.mapNotNull { span: TextSpan ->
        val start: Int = (span.start - first).coerceAtLeast(0)
        val end: Int = (span.end - first).coerceAtMost(trimmed.length)
        if (start < end) TextSpan(start = start, end = end, type = span.type, href = span.href) else null
    }
    return trimmed to adjusted
}

