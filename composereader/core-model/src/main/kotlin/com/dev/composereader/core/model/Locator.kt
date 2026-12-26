package com.dev.composereader.core.model

/**
 * Reading position anchor.
 *
 * [sectionIndex] is the stable part of the position: it is the index passed to
 * [Book.loadSection] and is valid for the lifetime of an opened [Book] with the same
 * sectioning. Applications should persist it together with a stable book identifier.
 *
 * [offset] counts UTF-16 code units (Kotlin String indices) in concatenated heading
 * and paragraph text, without separators. Images contribute zero. A renderer restores
 * the line containing the character, subject to scrolling limits.
 *
 * @property sectionIndex Index of the section loaded by [Book.loadSection].
 * @property offset Character offset inside the section.
 * @property progress Optional normalized reading progress, or `null` when unknown.
 */
public data class Locator(
    val sectionIndex: Int = 0,
    val offset: Int = 0,
    val progress: Float? = null,
)
