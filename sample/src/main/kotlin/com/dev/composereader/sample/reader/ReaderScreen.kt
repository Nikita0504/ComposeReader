package com.dev.composereader.sample.reader

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dev.composereader.compose.host.ReaderHost
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.TextBookRenderer
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.sample.ReaderScreenState
import kotlinx.coroutines.launch

private const val COPY = "copy"
private const val HIGHLIGHT = "highlight"
private val selectionActions = listOf(SelectionAction(COPY, "Copy"), SelectionAction(HIGHLIGHT, "Highlight"))

private enum class ReaderDialog { Contents, Appearance, Jump, Marks }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderScreen(state: ReaderScreenState, onBack: () -> Unit, onRetry: () -> Unit) {
    val session = (state as? ReaderScreenState.Ready)?.session
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val registry = remember {
        ReaderRegistry(renderers = listOf(TextBookRenderer { ref ->
            scope.launch { snackbar.showSnackbar("Internal link: $ref") }
        }))
    }
    var dialog by rememberSaveable { mutableStateOf<ReaderDialog?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(session?.title ?: "Reader", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = {
                    if (session != null) {
                        if (session.book.toc.isNotEmpty()) {
                            TextButton(onClick = { dialog = ReaderDialog.Contents }) { Text("Contents") }
                        }
                        TextButton(onClick = { dialog = ReaderDialog.Appearance }) { Text("Aa") }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (session != null && session.book.sectionCount > 0) {
                ReadingNavigation(
                    session,
                    onJump = { dialog = ReaderDialog.Jump },
                    onMarks = { dialog = ReaderDialog.Marks },
                )
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) {
            when (state) {
                ReaderScreenState.Loading -> CircularProgressIndicator()
                is ReaderScreenState.Failed -> Column(
                    Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Could not open book")
                    Text(state.reason)
                    TextButton(onClick = onRetry) { Text("Retry") }
                }
                is ReaderScreenState.Ready -> ReadingContent(state.session, registry, snackbar)
            }
        }
    }

    if (session != null) {
        val dismiss = { dialog = null }
        when (dialog) {
            ReaderDialog.Contents -> TocDialog(session.book.toc, dismiss) { entry ->
                dismiss()
                scope.launch { session.readerState.goTo(entry.locator) }
            }
            ReaderDialog.Appearance -> AppearanceDialog(session, dismiss)
            ReaderDialog.Jump -> JumpDialog(
                sectionCount = session.book.sectionCount,
                initialSection = session.readerState.currentSectionIndex,
                onDismiss = dismiss,
                onGo = { index ->
                    dismiss()
                    scope.launch { session.readerState.goToSection(index) }
                },
            )
            ReaderDialog.Marks -> MarksDialog(session, dismiss) { locator ->
                dismiss()
                scope.launch { session.readerState.goTo(locator) }
            }
            null -> Unit
        }
    }
}

@Composable
private fun ReadingContent(session: ReadingSession, registry: ReaderRegistry, snackbar: SnackbarHostState) {
    if (session.book.sectionCount == 0 && session.book.metadata.coverImageRef == null) {
        Text("This book has no readable sections.")
        return
    }

    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    ReaderHost(
        book = session.book,
        registry = registry,
        modifier = Modifier.fillMaxSize(),
        state = session.readerState,
        style = session.style,
        highlights = session.highlights,
        selectionActions = selectionActions,
        onSelectionAction = { action, selection ->
            when (action.id) {
                COPY -> scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(session.title, selection.selectedText)))
                    snackbar.showSnackbar("Copied selection")
                }
                HIGHLIGHT -> session.addHighlight(selection)
            }
        },
    )
}
