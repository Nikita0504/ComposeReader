package com.dev.composereader.sample.data

import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TocEntry

/**
 * Joins the two built-in documents. The first is plain TXT, so the FB2 volume
 * remains the only source of images and link targets.
 */
internal fun demoCollection(txt: Book, fb2: Book): TextBook {
    val boundary = txt.sectionCount
    return TextBook(
        metadata = BookMetadata(title = "TXT + FB2 collection"),
        toc = listOf(
            TocEntry("TXT document", Locator(0)),
            TocEntry("FB2 volume", Locator(boundary)),
        ) + fb2.toc.map { entry ->
            entry.copy(locator = entry.locator.copy(sectionIndex = boundary + entry.locator.sectionIndex))
        },
        sectionCount = boundary + fb2.sectionCount,
        sectionLoader = { index ->
            if (index < boundary) {
                txt.loadSection(index)
            } else {
                val blocks = fb2.loadSection(index - boundary)
                if (index == boundary) listOf(TextBlock.Heading(1, "FB2 volume")) + blocks else blocks
            }
        },
        resourceLoader = fb2::loadResource,
        onClose = {
            try {
                fb2.close()
            } finally {
                txt.close()
            }
        },
    )
}
