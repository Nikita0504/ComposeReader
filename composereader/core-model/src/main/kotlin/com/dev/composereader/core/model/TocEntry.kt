package com.dev.composereader.core.model

/**
 * One table-of-contents entry pointing to a location in a book.
 *
 * @property title Display title of the entry.
 * @property locator Target reading position.
 */
public data class TocEntry(
    val title: String,
    val locator: Locator,
)
