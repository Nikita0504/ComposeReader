package com.dev.composereader.core.model

/**
 * A contiguous text selection across one or more blocks, in document order.
 *
 * Each [TextAnchor] covers a range inside a single paragraph or heading block.
 * A selection inside one block has exactly one anchor; a multi-block selection
 * has one anchor per block it touches, including the partially selected first
 * and last blocks and fully selected blocks in between. Image blocks are never
 * included.
 *
 * [anchors] must be non-empty, ordered by `(sectionIndex, blockIndex)` and
 * contain at most one anchor per block. The library creates selections in this
 * form; applications storing multi-block annotations may persist the anchors or
 * the selection and resolve each anchor with [TextAnchorResolver] if parsing
 * changes.
 *
 * @property anchors Ordered, non-overlapping per-block segments of the selection.
 */
public data class TextSelection(
    val anchors: List<TextAnchor>,
) {
    init {
        require(anchors.isNotEmpty()) { "TextSelection anchors must not be empty" }
        for (index: Int in 1 until anchors.size) {
            val previous: TextAnchor = anchors[index - 1]
            val current: TextAnchor = anchors[index]
            require(
                current.sectionIndex > previous.sectionIndex ||
                    (
                        current.sectionIndex == previous.sectionIndex &&
                            current.blockIndex > previous.blockIndex
                        ),
            ) {
                "TextSelection anchors must be ordered by sectionIndex and blockIndex without duplicates"
            }
        }
    }

    /**
     * Selected text for the whole selection, with block segments joined by
     * line feed (`\n`).
     */
    public val selectedText: String
        get() = anchors.joinToString(separator = "\n") { anchor: TextAnchor -> anchor.selectedText }
}
