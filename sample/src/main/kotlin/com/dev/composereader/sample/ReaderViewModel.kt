package com.dev.composereader.sample

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dev.composereader.sample.data.BookRepository
import com.dev.composereader.sample.data.ReadingSource
import com.dev.composereader.sample.reader.ReadingSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal sealed interface ReaderScreenState {
    data object Loading : ReaderScreenState
    data class Failed(val reason: String) : ReaderScreenState
    data class Ready(val session: ReadingSession) : ReaderScreenState
}

internal class ReaderViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BookRepository(application)
    private var requestedSource: ReadingSource? = null
    private var openJob: Job? = null

    var readerVisible by mutableStateOf(false)
        private set
    var screenState by mutableStateOf<ReaderScreenState>(ReaderScreenState.Loading)
        private set

    fun open(source: ReadingSource) {
        val existing = (screenState as? ReaderScreenState.Ready)?.session
        if (existing != null && requestedSource == source) {
            resume()
            return
        }

        openJob?.cancel()
        existing?.book?.close()
        requestedSource = source
        screenState = ReaderScreenState.Loading
        readerVisible = true
        openJob = viewModelScope.launch {
            try {
                screenState = ReaderScreenState.Ready(ReadingSession(repository.open(source)))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                screenState = ReaderScreenState.Failed(error.message ?: "Unable to open this book.")
            }
        }
    }

    fun retry() {
        requestedSource?.let(::open)
    }

    fun showLibrary() {
        (screenState as? ReaderScreenState.Ready)?.session?.rememberPosition()
        if (screenState == ReaderScreenState.Loading) openJob?.cancel()
        readerVisible = false
    }

    fun resume() {
        val session = (screenState as? ReaderScreenState.Ready)?.session ?: return
        session.restorePosition()
        readerVisible = true
    }

    override fun onCleared() {
        (screenState as? ReaderScreenState.Ready)?.session?.book?.close()
    }
}
