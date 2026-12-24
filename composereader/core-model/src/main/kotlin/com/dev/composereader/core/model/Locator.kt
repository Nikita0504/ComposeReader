package com.dev.composereader.core.model

/**
 * Reading position independent of font size and pagination.
 *
 * @property sectionIndex Index of the section loaded by [Book.loadSection].
 * @property offset Renderer-defined offset inside the section used to restore the
 * in-section position (for example a scroll offset). Navigation is driven by
 * [sectionIndex]; [offset] is opaque to the core model.
 * @property progress Optional normalized reading progress.
 */
public data class Locator(
    val sectionIndex: Int = 0,
    val offset: Int = 0,
    val progress: Float? = null,
)
