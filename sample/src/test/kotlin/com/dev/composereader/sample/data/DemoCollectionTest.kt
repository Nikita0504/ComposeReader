package com.dev.composereader.sample.data

import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TocEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class DemoCollectionTest {
    @Test
    fun loadsSectionsOnDemandAndRemapsContents() = runBlocking {
        val reads = mutableListOf<String>()
        val closed = mutableListOf<String>()
        fun volume(name: String, count: Int) = TextBook(
            metadata = BookMetadata(title = name),
            toc = listOf(TocEntry("Chapter", Locator(count - 1))),
            sectionCount = count,
            sectionLoader = { index ->
                reads.add("$name:$index")
                listOf(TextBlock.Paragraph("$name $index"))
            },
            resourceLoader = { ref -> "$name:$ref".encodeToByteArray() },
            onClose = { closed.add(name) },
        )

        demoCollection(volume("txt", 2), volume("fb2", 3)).use { collection ->
            assertEquals(5, collection.sectionCount)
            assertEquals(listOf(0, 2, 4), collection.toc.map { it.locator.sectionIndex })
            assertEquals(emptyList<String>(), reads)
            assertEquals(listOf(TextBlock.Paragraph("txt 1")), collection.loadSection(1))
            assertEquals(TextBlock.Heading(1, "FB2 volume"), collection.loadSection(2).first())
            assertEquals(listOf(TextBlock.Paragraph("fb2 2")), collection.loadSection(4))
            assertEquals(listOf("txt:1", "fb2:0", "fb2:2"), reads)
            assertArrayEquals("fb2:cover".encodeToByteArray(), collection.loadResource("cover"))
        }
        assertEquals(listOf("fb2", "txt"), closed)
    }
}
