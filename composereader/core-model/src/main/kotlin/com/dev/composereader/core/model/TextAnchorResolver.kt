package com.dev.composereader.core.model

/**
 * Restores [TextAnchor] positions after text markup or sectioning changes.
 *
 * Resolution first checks the original position; if the quote is no longer
 * there, it searches for [TextAnchor.selectedText] and disambiguates duplicate
 * occurrences by [TextAnchor.contextBefore] and [TextAnchor.contextAfter].
 * Ambiguous matches return `null` so applications can decide whether to drop
 * or surface the annotation instead of highlighting the wrong text.
 *
 * Resolved anchors have their context refreshed from the new block text, limited
 * to [TextAnchor.MAX_CONTEXT_LENGTH] characters within that same block.
 */
public object TextAnchorResolver {

    /**
     * Resolves [anchor] inside [blockText], keeping the anchor's section and
     * block indices.
     *
     * Returns `null` when the quote is missing or occurs more than once with
     * equal context evidence.
     */
    public fun resolveInBlock(
        anchor: TextAnchor,
        blockText: String,
    ): TextAnchor? = resolveAcrossBlocks(
        anchor = anchor,
        blocks = listOf(
            SectionBlock(
                sectionIndex = anchor.sectionIndex,
                blockIndex = anchor.blockIndex,
                text = blockText,
            ),
        ),
    )

    /**
     * Resolves [anchor] against the blocks of [sectionIndex] after that section
     * was re-parsed.
     *
     * The anchor may move to another block inside the section. On a tie between
     * blocks, the original [TextAnchor.blockIndex] is preferred when it is the
     * only tied candidate in that block; otherwise the result is `null`.
     */
    public fun resolveInSection(
        anchor: TextAnchor,
        sectionIndex: Int,
        blocks: List<TextBlock>,
    ): TextAnchor? {
        require(sectionIndex >= 0) { "sectionIndex must be non-negative: $sectionIndex" }
        val candidates: List<SectionBlock> = blocks.mapIndexedNotNull { index: Int, block: TextBlock ->
            val text: String = block.selectableText() ?: return@mapIndexedNotNull null
            SectionBlock(sectionIndex = sectionIndex, blockIndex = index, text = text)
        }
        return resolveAcrossBlocks(anchor = anchor, blocks = candidates)
    }

    /**
     * Resolves [anchor] by searching the original section and sections within
     * [maxSectionDistance] of it. Loads only that section window through
     * [Book.loadSection].
     *
     * Prefers the original section/block when context scores tie. Returns `null`
     * when the book has no sections, the quote is missing, or the match remains
     * ambiguous.
     */
    public suspend fun resolveInBook(
        anchor: TextAnchor,
        book: Book,
        maxSectionDistance: Int = 1,
    ): TextAnchor? {
        require(maxSectionDistance >= 0) { "maxSectionDistance must be non-negative: $maxSectionDistance" }
        if (book.sectionCount <= 0) return null
        val center: Int = anchor.sectionIndex.coerceIn(0, book.sectionCount - 1)
        val firstSection: Int = (center - maxSectionDistance).coerceAtLeast(0)
        val lastSection: Int = (center + maxSectionDistance).coerceAtMost(book.sectionCount - 1)
        val candidates: MutableList<SectionBlock> = mutableListOf()
        for (sectionIndex: Int in firstSection..lastSection) {
            val blocks: List<TextBlock> = book.loadSection(sectionIndex)
            blocks.forEachIndexed { index: Int, block: TextBlock ->
                val text: String = block.selectableText() ?: return@forEachIndexed
                candidates += SectionBlock(
                    sectionIndex = sectionIndex,
                    blockIndex = index,
                    text = text,
                )
            }
        }
        return resolveAcrossBlocks(anchor = anchor, blocks = candidates)
    }
}

private data class SectionBlock(
    val sectionIndex: Int,
    val blockIndex: Int,
    val text: String,
)

private data class ScoredCandidate(
    val block: SectionBlock,
    val start: Int,
    val end: Int,
    val score: Int,
)

private fun resolveAcrossBlocks(
    anchor: TextAnchor,
    blocks: List<SectionBlock>,
): TextAnchor? {
    val originalBlock: SectionBlock? = blocks.firstOrNull { block: SectionBlock ->
        block.sectionIndex == anchor.sectionIndex && block.blockIndex == anchor.blockIndex
    }
    if (originalBlock != null && matchesAt(originalBlock.text, anchor.selectedText, anchor.start)) {
        return ScoredCandidate(
            block = originalBlock,
            start = anchor.start,
            end = anchor.start + anchor.selectedText.length,
            score = 0,
        ).toAnchor(anchor)
    }

    val candidates: MutableList<ScoredCandidate> = mutableListOf()
    for (block: SectionBlock in blocks) {
        var index: Int = block.text.indexOf(anchor.selectedText)
        while (index >= 0) {
            val end: Int = index + anchor.selectedText.length
            candidates += ScoredCandidate(
                block = block,
                start = index,
                end = end,
                score = contextScore(anchor, block.text, index, end),
            )
            index = block.text.indexOf(anchor.selectedText, startIndex = index + 1)
        }
    }
    if (candidates.isEmpty()) return null
    if (candidates.size == 1) return candidates.single().toAnchor(anchor)

    val bestScore: Int = candidates.maxOf { candidate: ScoredCandidate -> candidate.score }
    val best: List<ScoredCandidate> = candidates.filter { candidate: ScoredCandidate ->
        candidate.score == bestScore
    }
    if (best.size == 1) return best.single().toAnchor(anchor)

    val sameBlock: List<ScoredCandidate> = best.filter { candidate: ScoredCandidate ->
        candidate.block.sectionIndex == anchor.sectionIndex &&
            candidate.block.blockIndex == anchor.blockIndex
    }
    if (sameBlock.size == 1) return sameBlock.single().toAnchor(anchor)

    val sameSection: List<ScoredCandidate> = best.filter { candidate: ScoredCandidate ->
        candidate.block.sectionIndex == anchor.sectionIndex
    }
    if (sameSection.size == 1) return sameSection.single().toAnchor(anchor)

    return null
}

private fun matchesAt(text: String, quote: String, start: Int): Boolean {
    if (start < 0 || start + quote.length > text.length) return false
    return text.regionMatches(start, quote, 0, quote.length)
}

private fun contextScore(anchor: TextAnchor, text: String, start: Int, end: Int): Int {
    val beforeMatch: Int = matchingSuffixLength(text, start, anchor.contextBefore)
    val afterMatch: Int = matchingPrefixLength(text, end, anchor.contextAfter)
    return beforeMatch + afterMatch
}

private fun matchingSuffixLength(text: String, start: Int, context: String?): Int {
    if (context.isNullOrEmpty()) return 0
    val maxLength: Int = minOf(context.length, start)
    var matched: Int = 0
    while (matched < maxLength &&
        text[start - 1 - matched] == context[context.length - 1 - matched]
    ) {
        matched += 1
    }
    return matched
}

private fun matchingPrefixLength(text: String, end: Int, context: String?): Int {
    if (context.isNullOrEmpty()) return 0
    val maxLength: Int = minOf(context.length, text.length - end)
    var matched: Int = 0
    while (matched < maxLength && text[end + matched] == context[matched]) {
        matched += 1
    }
    return matched
}

private fun ScoredCandidate.toAnchor(source: TextAnchor): TextAnchor {
    val limit: Int = TextAnchor.MAX_CONTEXT_LENGTH
    val contextStart: Int = (start - limit).coerceAtLeast(0)
    val contextEnd: Int = (end + limit).coerceAtMost(block.text.length)
    return TextAnchor(
        sectionIndex = block.sectionIndex,
        blockIndex = block.blockIndex,
        start = start,
        end = end,
        selectedText = source.selectedText,
        contextBefore = block.text.substring(contextStart, start).ifEmpty { null },
        contextAfter = block.text.substring(end, contextEnd).ifEmpty { null },
    )
}

private fun TextBlock.selectableText(): String? = when (this) {
    is TextBlock.Paragraph -> text
    is TextBlock.Heading -> text
    is TextBlock.Image -> null
}
