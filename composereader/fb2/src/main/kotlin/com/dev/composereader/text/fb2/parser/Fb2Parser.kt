package com.dev.composereader.text.fb2.parser

import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import okio.ByteString.Companion.decodeBase64
import okio.Source
import okio.buffer
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

internal typealias PullParserFactory = () -> XmlPullParser

/**
 * Streams an FB2 document with [XmlPullParser] without materializing the whole file.
 */
internal object Fb2Parser {
    private val SPAN_TYPES: Map<String, SpanType> = mapOf(
        "strong" to SpanType.Bold,
        "emphasis" to SpanType.Italic,
        "strikethrough" to SpanType.Strikethrough,
        "a" to SpanType.Link,
    )
    private val PARAGRAPH_TAGS: Set<String> = setOf("p", "v", "subtitle", "text-author")

    fun parse(
        input: Source,
        newParser: PullParserFactory = { KXmlParser() },
        checkCancelled: () -> Unit = {},
    ): ParsedFb2 {
        val sections: MutableList<Fb2Section> = mutableListOf()
        val metadata: BookMetadata = parseStreaming(input, newParser, checkCancelled = checkCancelled) {
            sections.add(it)
        }
        return ParsedFb2(metadata, sections)
    }

    /**
     * Streams sections to [onSection], splitting oversized sections by [maxSectionChars].
     * Only one piece is held in memory at a time.
     */
    fun parseStreaming(
        input: Source,
        newParser: PullParserFactory = { KXmlParser() },
        maxSectionChars: Int = DEFAULT_MAX_SECTION_CHARS,
        checkCancelled: () -> Unit = {},
        stopRequested: () -> Boolean = { false },
        onSection: (Fb2Section) -> Unit,
    ): BookMetadata {
        require(maxSectionChars > 0) { "maxSectionChars must be positive" }
        val parser: XmlPullParser = newParser().apply {
            setInput(openFb2Reader(input.buffer().inputStream(), skipBinaries = true))
        }
        var depth = 0
        var piece: MutablePiece? = null
        var inDescription = false
        var inTitleInfo = false
        var inAuthor = false
        var bookTitle: String? = null
        var author: String? = null
        var coverImageRef: String? = null
        val authorParts: MutableList<String> = mutableListOf()

        fun flush() {
            val current: MutablePiece = piece ?: return
            piece = null
            if (current.title == null && current.blocks.isEmpty()) return
            val blocks: MutableList<TextBlock> = mutableListOf()
            current.title?.let { blocks.add(TextBlock.Heading(level = (current.level + 1).coerceAtMost(6), text = it)) }
            blocks.addAll(current.blocks)
            onSection(Fb2Section(current.title, blocks, current.level, current.continuation))
            checkCancelled()
        }

        fun add(blocks: List<TextBlock>) {
            if (blocks.isEmpty()) return
            val current: MutablePiece = piece
                ?: MutablePiece(level = depth.coerceAtLeast(1), continuation = true).also { piece = it }
            for (block: TextBlock in blocks) {
                current.blocks.add(block)
                current.chars += when (block) {
                    is TextBlock.Paragraph -> block.text.length
                    is TextBlock.Heading -> block.text.length
                    is TextBlock.Image -> 200
                }
            }
            if (current.chars >= maxSectionChars) flush()
        }

        var event: Int = parser.eventType
        var seen = 0
        while (event != XmlPullParser.END_DOCUMENT) {
            if (seen++ % 256 == 0) checkCancelled()
            when (event) {
                XmlPullParser.START_TAG -> when (parser.localName()) {
                    "description" -> inDescription = true
                    "title-info" -> if (inDescription) inTitleInfo = true
                    "book-title" -> {
                        val value: String = parser.readText()
                        if (inTitleInfo && bookTitle == null) bookTitle = value.ifEmpty { null }
                    }
                    "author" -> if (inTitleInfo && author == null) {
                        inAuthor = true
                        authorParts.clear()
                    }
                    "first-name", "middle-name", "last-name" -> {
                        val value: String = parser.readText()
                        if (inAuthor && value.isNotEmpty()) authorParts.add(value)
                    }
                    "section" -> {
                        flush()
                        depth++
                        piece = MutablePiece(level = depth, continuation = false)
                    }
                    "title" -> {
                        val value: String = parser.readText()
                        val current: MutablePiece? = piece
                        if (current != null && depth > 0 && !current.continuation &&
                            current.title == null && current.blocks.isEmpty()
                        ) {
                            current.title = value.ifEmpty { null }
                        }
                    }
                    "image" -> {
                        val ref: String? = parser.hrefAttribute()
                        if (ref != null) {
                            if (inDescription) {
                                if (coverImageRef == null) coverImageRef = ref
                            } else {
                                add(listOf(TextBlock.Image(ref = ref, alt = ref)))
                            }
                        }
                        parser.skipElement()
                    }
                    in PARAGRAPH_TAGS -> if (!inDescription) add(parser.readParagraphBlocks(SPAN_TYPES))
                    "binary" -> parser.skipElement()
                }

                XmlPullParser.END_TAG -> when (parser.localName()) {
                    "description" -> inDescription = false
                    "title-info" -> inTitleInfo = false
                    "author" -> if (inAuthor) {
                        author = authorParts.joinToString(" ").ifEmpty { null }
                        inAuthor = false
                    }
                    "section" -> {
                        flush()
                        depth = (depth - 1).coerceAtLeast(0)
                        checkCancelled()
                    }
                }
            }
            if (stopRequested()) break
            event = parser.nextTolerant()
        }
        if (!stopRequested()) flush()
        return BookMetadata(
            title = bookTitle?.takeIf { it.isNotBlank() },
            author = author?.takeIf { it.isNotBlank() },
            coverImageRef = coverImageRef,
        )
    }

    /** Second pass: decodes a single [binary] by [id] without keeping other binaries in memory. */
    fun readBinary(
        input: Source,
        id: String,
        newParser: PullParserFactory = { KXmlParser() },
    ): ByteArray? {
        val parser: XmlPullParser = newParser().apply {
            setInput(openFb2Reader(input.buffer().inputStream(), skipBinaries = false))
        }
        var event: Int = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.localName() == "binary") {
                if (parser.attr("id") == id) {
                    val base64: String = try {
                        parser.nextText()
                    } catch (error: XmlPullParserException) {
                        return null
                    }
                    return runCatching { base64.decodeBase64()?.toByteArray() }.getOrNull()
                }
                parser.skipElement()
            }
            event = parser.nextTolerant()
        }
        return null
    }
}
