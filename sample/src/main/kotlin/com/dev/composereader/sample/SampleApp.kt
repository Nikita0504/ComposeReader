package com.dev.composereader.sample

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.dev.composereader.sample.data.ReadingSource
import com.dev.composereader.sample.library.LibraryScreen
import com.dev.composereader.sample.reader.ReaderScreen

@Composable
internal fun SampleApp(model: ReaderViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) model.open(ReadingSource.Document(uri))
    }
    BackHandler(enabled = model.readerVisible, onBack = model::showLibrary)

    MaterialTheme {
        if (model.readerVisible) {
            ReaderScreen(model.screenState, onBack = model::showLibrary, onRetry = model::retry)
        } else {
            val current = (model.screenState as? ReaderScreenState.Ready)?.session
            LibraryScreen(current?.title, model::resume, model::open) { picker.launch("*/*") }
        }
    }
}
