package com.dev.composereader.core.model

/**
 * Styled range inside a [TextBlock.Paragraph].
 *
 * @property start Inclusive start character index.
 * @property end Exclusive end character index.
 * @property type Semantic span type.
 * @property href Optional link target for [SpanType.Link].
 */
public data class TextSpan(
    val start: Int,
    val end: Int,
    val type: SpanType,
    val href: String? = null,
)

/**
 * Supported inline span semantics for text blocks.
 */
public enum class SpanType {
    /** Strong/bold text. */
    Bold,

    /** Emphasized/italic text. */
    Italic,

    /** Link text. */
    Link,

    /** Strikethrough text. */
    Strikethrough,
}

/**
 * A renderable block of book content.
 */
public sealed interface TextBlock {
    /**
     * A paragraph with optional inline [spans].
     */
    public data class Paragraph(
        val text: String,
        val spans: List<TextSpan> = emptyList(),
    ) : TextBlock

    /**
     * A heading with a semantic [level].
     */
    public data class Heading(
        val level: Int,
        val text: String,
    ) : TextBlock

    /**
     * An image referenced by a book resource id.
     *
     * @property ref Resource identifier from the source document (for FB2: binary id).
     * @property alt Optional alternative text or caption.
     */
    public data class Image(
        val ref: String,
        val alt: String? = null,
    ) : TextBlock
}
