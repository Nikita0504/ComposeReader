package com.dev.composereader.core.model

/**
 * Reading position anchor.
 *
 * [sectionIndex] is the stable part of the position: it is the index passed to
 * [Book.loadSection] and is valid for the lifetime of an opened [Book] with the same
 * sectioning. Applications should persist it together with a stable book identifier.
 *
 * [offset] is renderer-defined and opaque to the core model. The built-in Compose
 * text renderer stores a scroll offset in pixels, so restoring [offset] is best-effort
 * and may land at a different place after font, layout, or screen-size changes.
 * Restoring by [sectionIndex] is reliable.
 *
 * @property sectionIndex Index of the section loaded by [Book.loadSection].
 * @property offset Renderer-defined offset inside the section.
 * @property progress Optional normalized reading progress, or `null` when unknown.
 */
public data class Locator(
    val sectionIndex: Int = 0,
    val offset: Int = 0,
    val progress: Float? = null,
)
