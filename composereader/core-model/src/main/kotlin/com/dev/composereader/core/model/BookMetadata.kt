package com.dev.composereader.core.model

/**
 * Basic metadata extracted from a book source.
 *
 * @property title Book title, when available.
 * @property author Main author display name, when available.
 * @property coverImageRef Resource reference for cover image, when available.
 */
public data class BookMetadata(
    val title: String? = null,
    val author: String? = null,
    val coverImageRef: String? = null,
)
