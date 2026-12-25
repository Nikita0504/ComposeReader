package com.dev.composereader.compose.selection

import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextSelection

internal data class DocumentPosition(
    val sectionIndex: Int,
    val blockIndex: Int,
    val offset: Int,
) : Comparable<DocumentPosition> {
    override fun compareTo(other: DocumentPosition): Int {
        if (sectionIndex != other.sectionIndex) return sectionIndex.compareTo(other.sectionIndex)
        if (blockIndex != other.blockIndex) return blockIndex.compareTo(other.blockIndex)
        return offset.compareTo(other.offset)
    }
}

/**
 * Builds a [TextSelection] between two document positions, in either order.
 *
 * [blocksInSection] supplies the selectable text blocks of a section keyed by
 * their original block index (non-text or empty blocks are omitted). Images and
 * empty blocks are skipped; partially selected first/last blocks and fully
 * selected middle blocks become ordered [TextAnchor] segments.
 */
internal fun TextSelection.startPosition(): DocumentPosition {
    val first: TextAnchor = anchors.first()
    return DocumentPosition(first.sectionIndex, first.blockIndex, first.start)
}

internal fun TextSelection.endPosition(): DocumentPosition {
    val last: TextAnchor = anchors.last()
    return DocumentPosition(last.sectionIndex, last.blockIndex, last.end)
}

internal fun TextSelection.contains(position: DocumentPosition): Boolean =
    anchors.any { anchor: TextAnchor ->
        anchor.sectionIndex == position.sectionIndex &&
            anchor.blockIndex == position.blockIndex &&
            position.offset in anchor.start until anchor.end
    }

internal fun buildTextSelection(
    startInput: DocumentPosition,
    endInput: DocumentPosition,
    blocksInSection: (Int) -> Map<Int, String>,
): TextSelection? {
    val start: DocumentPosition
    val end: DocumentPosition
    if (startInput <= endInput) {
        start = startInput
        end = endInput
    } else {
        start = endInput
        end = startInput
    }
    if (start == end) return null

    val anchors: MutableList<TextAnchor> = mutableListOf()
    for (sectionIndex: Int in start.sectionIndex..end.sectionIndex) {
        val sectionTexts: Map<Int, String> = blocksInSection(sectionIndex)
        if (sectionTexts.isEmpty()) continue
        val firstBlock: Int = if (sectionIndex == start.sectionIndex) {
            start.blockIndex
        } else {
            sectionTexts.keys.min()
        }
        val lastBlock: Int = if (sectionIndex == end.sectionIndex) {
            end.blockIndex
        } else {
            sectionTexts.keys.max()
        }
        if (firstBlock > lastBlock) continue

        for (blockIndex: Int in firstBlock..lastBlock) {
            val text: String = sectionTexts[blockIndex] ?: continue
            if (text.isEmpty()) continue
            val from: Int = if (sectionIndex == start.sectionIndex && blockIndex == start.blockIndex) {
                start.offset
            } else {
                0
            }
            val to: Int = if (sectionIndex == end.sectionIndex && blockIndex == end.blockIndex) {
                end.offset
            } else {
                text.length
            }
            val clampedFrom: Int = from.coerceIn(0, text.length)
            val clampedTo: Int = to.coerceIn(clampedFrom, text.length)
            if (clampedTo <= clampedFrom) continue
            val anchor: TextAnchor? = createTextAnchor(
                sectionIndex = sectionIndex,
                blockIndex = blockIndex,
                blockText = text,
                start = clampedFrom,
                end = clampedTo,
            )
            if (anchor != null) anchors += anchor
        }
    }
    return if (anchors.isEmpty()) null else TextSelection(anchors)
}
