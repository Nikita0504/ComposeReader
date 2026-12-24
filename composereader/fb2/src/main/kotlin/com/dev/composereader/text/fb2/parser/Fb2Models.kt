package com.dev.composereader.text.fb2.parser

import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.TextBlock

internal const val DEFAULT_MAX_SECTION_CHARS: Int = 2_500

internal data class Fb2Section(
    val title: String?,
    val blocks: List<TextBlock>,
    val level: Int = 1,
    val continuation: Boolean = false,
)

internal data class ParsedFb2(
    val metadata: BookMetadata,
    val sections: List<Fb2Section>,
)

internal class MutablePiece(
    val level: Int,
    val continuation: Boolean,
) {
    var title: String? = null
    val blocks: MutableList<TextBlock> = mutableListOf()
    var chars: Int = 0
}
