package com.dev.composereader.compose.render

internal data class BlockKey(
    val sectionIndex: Int,
    val blockIndex: Int,
)

internal fun groupHighlightsByBlock(
    highlights: List<TextHighlight>,
): Map<BlockKey, List<TextHighlight>> =
    highlights.groupBy { highlight: TextHighlight ->
        BlockKey(
            sectionIndex = highlight.anchor.sectionIndex,
            blockIndex = highlight.anchor.blockIndex,
        )
    }
