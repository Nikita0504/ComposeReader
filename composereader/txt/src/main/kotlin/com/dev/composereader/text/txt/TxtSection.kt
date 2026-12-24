package com.dev.composereader.text.txt

/**
 * Byte range of one TXT section inside the source.
 */
internal data class TxtSection(
    val offset: Long,
    val length: Int,
)
