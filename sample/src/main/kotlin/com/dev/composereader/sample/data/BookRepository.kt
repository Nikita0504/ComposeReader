package com.dev.composereader.sample.data

import android.content.Context
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.sample.demoFb2
import com.dev.composereader.sample.demoText
import com.dev.composereader.text.fb2.Fb2Opener
import com.dev.composereader.text.txt.TxtOpener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath

/** Connects the sample's sources to the library's format registry. */
internal class BookRepository(private val context: Context) {
    private val openers = ReaderRegistry(
        openers = listOf(
            TxtOpener(sectionSizeBytes = 512),
            Fb2Opener(context.cacheDir.toOkioPath(), ::cacheKeyOf),
        ),
    )
    private val uncachedFb2 = Fb2Opener()

    suspend fun open(source: ReadingSource): Book = when (source) {
        ReadingSource.Txt -> openers.open(demoTxt())
        ReadingSource.Fb2 -> openers.open(demoFb2())
        ReadingSource.Collection -> openCollection()
        is ReadingSource.Document -> {
            val document = withContext(Dispatchers.IO) { documentSource(context, source.uri) }
            // Some providers omit revision metadata. A persistent cache could become stale.
            if (uncachedFb2.canOpen(document) && document.lastModified <= 0L) {
                uncachedFb2.open(document)
            } else {
                openers.open(document)
            }
        }
    }

    private suspend fun openCollection(): Book {
        val txt = openers.open(demoTxt())
        try {
            return demoCollection(txt, openers.open(demoFb2()))
        } catch (error: Exception) {
            txt.close()
            throw error
        }
    }

    private fun demoTxt() = BookSource.BytesSource(demoText.encodeToByteArray(), "demo.txt")
    private fun demoFb2() = BookSource.BytesSource(demoFb2.encodeToByteArray(), "demo.fb2")
}
