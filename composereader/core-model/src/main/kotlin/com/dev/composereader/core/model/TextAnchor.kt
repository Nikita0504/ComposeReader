package com.dev.composereader.core.model

/**
 * Font-independent anchor of a text range inside a single text block.
 *
 * The anchor addresses the structure of an opened book rather than screen
 * coordinates:
 * - [sectionIndex] is the index passed to [Book.loadSection];
 * - [blockIndex] is the zero-based index of the block in the loaded section list;
 * - [start] and [end] are character offsets into the text of that block
 *   ([TextBlock.Paragraph.text] or [TextBlock.Heading.text]).
 *
 * [start] is inclusive and [end] is exclusive. [selectedText] is the quote that
 * was selected when the anchor was created. It is a recovery hint: if sectioning
 * or markup changes between versions, [start]/[end] may no longer match the
 * current text, while [selectedText], [contextBefore] and [contextAfter] can be
 * used by the application to re-locate the quote. For the same reason the length
 * of [selectedText] is not required to equal `end - start`.
 *
 * [contextBefore] and [contextAfter] are optional short hints from the same
 * block as the selection (never from adjacent blocks or sections). They are
 * `null` when no context is available. Callers creating a fresh anchor should
 * limit the context length to [MAX_CONTEXT_LENGTH]. [TextAnchorResolver] uses
 * the quote and context to re-locate an anchor after parsing changes.
 *
 * Validation:
 * - [sectionIndex] and [blockIndex] must be non-negative;
 * - [start] must be non-negative and [end] must be greater than [start];
 * - [selectedText] must not be empty.
 *
 * Anchors never refer to image blocks, and they are not a reading position:
 * use [Locator] for a positional bookmark without a text range.
 *
 * @property sectionIndex Index of the section loaded by [Book.loadSection].
 * @property blockIndex Zero-based index of the block inside the section.
 * @property start Inclusive start character offset in the block text.
 * @property end Exclusive end character offset in the block text.
 * @property selectedText Quoted text selected at anchor creation.
 * @property contextBefore Optional short text immediately before [start] in the same block.
 * @property contextAfter Optional short text immediately after [end] in the same block.
 */
public data class TextAnchor(
    val sectionIndex: Int,
    val blockIndex: Int,
    val start: Int,
    val end: Int,
    val selectedText: String,
    val contextBefore: String? = null,
    val contextAfter: String? = null,
) {
    init {
        require(sectionIndex >= 0) { "sectionIndex must be non-negative: $sectionIndex" }
        require(blockIndex >= 0) { "blockIndex must be non-negative: $blockIndex" }
        require(start >= 0) { "start must be non-negative: $start" }
        require(end > start) { "end must be greater than start: start=$start, end=$end" }
        require(selectedText.isNotEmpty()) { "selectedText must not be empty" }
    }

    public companion object {
        /** Recommended maximum length of [contextBefore] and [contextAfter]. */
        public const val MAX_CONTEXT_LENGTH: Int = 32
    }
}
