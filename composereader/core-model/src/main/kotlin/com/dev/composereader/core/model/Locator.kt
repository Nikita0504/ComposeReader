package com.dev.composereader.core.model

/**
 * Reading position independent of font size and pagination.
 *
 * @property sectionIndex Index of the section loaded by [Book.loadSection].
 * @property offset Character offset inside the section.
 * @property progress Optional normalized reading progress.
 */
public data class Locator(
    val sectionIndex: Int = 0,
    val offset: Int = 0,
    val progress: Float? = null,
)
