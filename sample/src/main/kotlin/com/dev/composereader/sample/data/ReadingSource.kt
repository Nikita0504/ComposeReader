package com.dev.composereader.sample.data

import android.net.Uri

internal sealed interface ReadingSource {
    data object Txt : ReadingSource
    data object Fb2 : ReadingSource
    data object Collection : ReadingSource
    data class Document(val uri: Uri) : ReadingSource
}
