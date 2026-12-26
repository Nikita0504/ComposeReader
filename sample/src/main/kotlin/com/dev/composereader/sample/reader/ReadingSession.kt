package com.dev.composereader.sample.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.dev.composereader.compose.render.TextHighlight
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextSelection

internal class ReadingSession(val book: Book) {
    var readerState by mutableStateOf(ReaderState())
        private set
    private var resumePosition = Locator()
    val title: String get() = book.metadata.title ?: "Untitled book"

    var fontSize by mutableStateOf(18f)
    var lineHeight by mutableStateOf(28f)
    var sepia by mutableStateOf(false)

    val style: ReaderStyle
        get() = (if (sepia) ReaderStyle.Sepia else ReaderStyle()).copy(
            fontSize = fontSize.sp,
            lineHeight = lineHeight.sp,
        )

    var bookmark by mutableStateOf<Locator?>(null)
        private set
    var highlights by mutableStateOf(emptyList<TextHighlight>())
        private set

    fun rememberPosition() {
        resumePosition = readerState.locator
    }

    fun restorePosition() {
        readerState = ReaderState(initialLocator = resumePosition)
    }

    fun saveBookmark() {
        bookmark = readerState.locator
    }

    fun addHighlight(selection: TextSelection) {
        highlights = (highlights + selection.anchors.map { anchor ->
            TextHighlight(anchor = anchor, backgroundColor = Color(0x66FFC107))
        }).distinct()
    }

    fun clearHighlights() {
        highlights = emptyList()
    }
}
