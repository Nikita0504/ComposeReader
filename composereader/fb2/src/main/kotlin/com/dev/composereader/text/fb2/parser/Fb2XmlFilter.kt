package com.dev.composereader.text.fb2.parser

internal data class Fb2XmlChunk(
    val text: String,
    val carry: String,
    val inBinary: Boolean,
)

/** Filters one chunk of FB2 XML, leaving incomplete tokens in [Fb2XmlChunk.carry]. */
internal fun filterFb2Xml(
    raw: String,
    eof: Boolean,
    skipBinaries: Boolean,
    inBinary: Boolean = false,
): Fb2XmlChunk {
    if (inBinary) {
        val close: Int = findBinaryClose(raw, 0)
        if (close < 0) {
            return Fb2XmlChunk(
                text = if (eof) "</binary>" else "",
                carry = if (eof) "" else tailOf(raw, BINARY_CLOSE_MARKER.length),
                inBinary = !eof,
            )
        }
        val rest: Fb2XmlChunk = filterFb2Xml(
            raw = raw.substring(close),
            eof = eof,
            skipBinaries = skipBinaries,
            inBinary = false,
        )
        return Fb2XmlChunk("</binary>" + rest.text, rest.carry, rest.inBinary)
    }

    val out = StringBuilder()
    var cursor = 0
    while (cursor < raw.length) {
        val lt: Int = raw.indexOf('<', cursor)
        if (lt < 0) {
            val cut: Int = incompleteRefBoundary(raw, cursor, safeCut(raw, cursor, eof))
            out.append(expandSupplementary(raw.substring(cursor, cut)))
            return Fb2XmlChunk(out.toString(), raw.substring(cut), false)
        }
        val textEnd: Int = incompleteRefBoundary(raw, cursor, lt)
        if (textEnd < lt) return Fb2XmlChunk(out.toString(), raw.substring(textEnd), false)
        if (lt > cursor) out.append(expandSupplementary(raw.substring(cursor, lt)))

        when {
            raw.startsWith("<!--", lt) -> {
                val end: Int = raw.indexOf("-->", lt + 4)
                if (end < 0) return unfinished(out, raw, lt, eof)
                out.append(raw, lt, end + 3)
                cursor = end + 3
            }

            raw.startsWith("<![CDATA[", lt) -> {
                val end: Int = raw.indexOf("]]>", lt + 9)
                if (end < 0) return unfinished(out, raw, lt, eof)
                out.append(raw, lt, end + 3)
                cursor = end + 3
            }

            else -> {
                val end: Int = findTagEnd(raw, lt + 1)
                if (end < 0) return unfinished(out, raw, lt, eof)
                val tag: String = raw.substring(lt, end + 1)
                out.append(tag)
                cursor = end + 1
                if (skipBinaries && isBinaryStartTag(tag)) {
                    val close: Int = findBinaryClose(raw, cursor)
                    if (close < 0) {
                        if (eof) {
                            out.append("</binary>")
                            return Fb2XmlChunk(out.toString(), "", false)
                        }
                        return Fb2XmlChunk(out.toString(), tailOf(raw, BINARY_CLOSE_MARKER.length), true)
                    }
                    out.append("</binary>")
                    cursor = close
                }
            }
        }
    }
    return Fb2XmlChunk(out.toString(), "", false)
}

private fun unfinished(out: StringBuilder, raw: String, from: Int, eof: Boolean): Fb2XmlChunk {
    if (!eof) return Fb2XmlChunk(out.toString(), raw.substring(from), false)
    out.append(raw.substring(from))
    return Fb2XmlChunk(out.toString(), "", false)
}

private fun safeCut(raw: String, from: Int, eof: Boolean): Int =
    if (eof) raw.length else maxOf(from, raw.length - MAX_CARRY)

/** Moves [end] back to the start of a numeric reference that continues past it. */
private fun incompleteRefBoundary(raw: String, from: Int, end: Int): Int {
    val start: Int = maxOf(from, end - MAX_REF_LENGTH)
    for (index in end - 2 downTo start) {
        if (raw[index] == '&' && raw[index + 1] == '#' && raw.indexOf(';', index + 2) >= end) {
            return index
        }
    }
    return end
}

private fun tailOf(raw: String, size: Int): String =
    raw.substring(maxOf(0, raw.length - size))

private fun findTagEnd(raw: String, from: Int): Int {
    var quote: Char? = null
    for (index in from until raw.length) {
        val char: Char = raw[index]
        when {
            quote != null -> if (char == quote) quote = null
            char == '"' || char == '\'' -> quote = char
            char == '>' -> return index
        }
    }
    return -1
}

private fun isBinaryStartTag(tag: String): Boolean {
    if (tag.endsWith("/>")) return false
    val nameStart: Int = tag.indexOf('<') + 1
    val colon: Int = tag.indexOf(':', nameStart)
    val name: String = tag.substring(if (colon > nameStart) colon + 1 else nameStart)
    return name == "binary" || (name.startsWith("binary") && name[6].isWhitespace())
}

private fun findBinaryClose(raw: String, from: Int): Int {
    var search: Int = from
    while (search < raw.length) {
        val start: Int = raw.indexOf(BINARY_CLOSE_MARKER, search)
        if (start < 0) return -1
        val after: Int = start + BINARY_CLOSE_MARKER.length
        if (after >= raw.length) return -1
        if (!raw[after].isWhitespace() && raw[after] != '>') {
            search = after
            continue
        }
        val end: Int = raw.indexOf('>', after)
        if (end < 0) return -1
        return end + 1
    }
    return -1
}

private fun expandSupplementary(text: String): String {
    if (!text.contains("&#")) return text
    return NUMERIC_REFS.replace(text) { match: MatchResult ->
        val codePoint: Int = match.groupValues[1].toIntOrNull(16)
            ?: match.groupValues[2].toIntOrNull()
            ?: return@replace match.value
        if (codePoint > 0xFFFF && Character.isValidCodePoint(codePoint)) {
            String(Character.toChars(codePoint))
        } else {
            match.value
        }
    }
}

private const val MAX_CARRY: Int = 64

private const val MAX_REF_LENGTH: Int = 16

private const val BINARY_CLOSE_MARKER: String = "</binary"

private val NUMERIC_REFS: Regex = Regex("""&#(?:x([0-9a-fA-F]+)|(\d+));""")
