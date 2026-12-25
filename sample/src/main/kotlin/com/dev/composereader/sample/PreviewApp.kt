package com.dev.composereader.sample

import android.content.ClipData
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dev.composereader.compose.host.ReaderHost
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.TextBookRenderer
import com.dev.composereader.compose.render.TextHighlight
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.TextSelection
import com.dev.composereader.core.model.TocEntry
import com.dev.composereader.text.fb2.Fb2Opener
import com.dev.composereader.text.txt.TxtOpener
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PreviewApp() {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val registry = remember {
        ReaderRegistry(
            openers = listOf(
                TxtOpener(sectionSizeBytes = 512),
                Fb2Opener(cacheRoot = context.cacheDir.toOkioPath(), cacheKeyOf = ::cacheKeyOf),
            ),
            renderers = listOf(
                TextBookRenderer(
                    onLinkClick = { ref: String ->
                        scope.launch {
                            snackbarHostState.showSnackbar("Link clicked: $ref")
                        }
                    },
                ),
            ),
        )
    }

    var format by rememberSaveable { mutableStateOf(DemoFormat.Fb2) }
    var selectedUriString by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedUri: Uri? = remember(selectedUriString) { selectedUriString?.let(Uri::parse) }
    var book by remember { mutableStateOf<Book?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    val readerState = rememberSaveable(format, selectedUriString, saver = ReaderState.Saver) {
        ReaderState()
    }

    var fontSizeSp by rememberSaveable { mutableStateOf(18f) }
    var lineHeightSp by rememberSaveable { mutableStateOf(28f) }
    var sepia by rememberSaveable { mutableStateOf(false) }
    val baseStyle: ReaderStyle = if (sepia) ReaderStyle.Sepia else ReaderStyle()
    val style: ReaderStyle = baseStyle.copy(
        fontSize = fontSizeSp.sp,
        lineHeight = lineHeightSp.sp,
    )

    var showStyle by rememberSaveable { mutableStateOf(false) }
    var showToc by rememberSaveable { mutableStateOf(false) }
    var showJump by rememberSaveable { mutableStateOf(false) }
    var highlights by remember { mutableStateOf(emptyList<TextHighlight>()) }
    val selectionActions = remember {
        listOf(
            SelectionAction(id = COPY_ACTION_ID, label = "Copy"),
            SelectionAction(id = HIGHLIGHT_ACTION_ID, label = "Highlight"),
        )
    }

    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        selectedUriString = uri?.toString()
        if (uri != null) {
            format = formatFromName(uri.displayName(context))
        }
    }

    LaunchedEffect(format, selectedUriString) {
        book = null
        highlights = emptyList()
        error = null
        loading = true
        try {
            val source = currentSource(context, format, selectedUri)
            book = registry.open(source)
        } catch (throwable: Throwable) {
            error = throwable.message ?: "Failed to open book"
        } finally {
            loading = false
        }
    }

    val openedBook: Book? = book
    DisposableEffect(openedBook) {
        onDispose { openedBook?.close() }
    }

    val currentBook: Book? = book
    val sectionCount: Int = currentBook?.sectionCount ?: 0
    val sectionIndex: Int by remember(readerState, currentBook) {
        derivedStateOf { readerState.currentSectionIndex }
    }
    val sourceLabel: String = remember(selectedUri, format, context) {
        selectedUri?.let { uri -> uri.displayName(context) ?: uri.toString() }
            ?: when (format) {
                DemoFormat.Txt -> "TXT demo"
                DemoFormat.Fb2 -> "FB2 demo"
            }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = currentBook?.metadata?.title ?: "ComposeReader Preview",
                            maxLines = 1,
                        )
                        val author: String? = currentBook?.metadata?.author
                        if (!author.isNullOrBlank()) {
                            Text(
                                text = author,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    TextButton(onClick = { showStyle = !showStyle }) { Text("Aa") }
                    TextButton(
                        onClick = { showToc = true },
                        enabled = currentBook?.toc?.isNotEmpty() == true,
                    ) {
                        Text("TOC")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(onClick = { pickLauncher.launch("*/*") }) { Text("Open file") }
                FilledTonalButton(onClick = {
                    selectedUriString = null
                    format = DemoFormat.Txt
                }) {
                    Text("TXT demo")
                }
                FilledTonalButton(onClick = {
                    selectedUriString = null
                    format = DemoFormat.Fb2
                }) {
                    Text("FB2 demo")
                }
                FilledTonalButton(
                    onClick = {
                        val locator = readerState.locator
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Bookmark position: section ${locator.sectionIndex + 1}, offset ${locator.offset}",
                            )
                        }
                    },
                    enabled = currentBook != null,
                ) {
                    Text("Bookmark position")
                }
                Text(
                    text = sourceLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showStyle) {
                StylePanel(
                    fontSizeSp = fontSizeSp,
                    lineHeightSp = lineHeightSp,
                    sepia = sepia,
                    onFontSizeChange = { value: Float ->
                        fontSizeSp = value
                        if (lineHeightSp < value * 1.2f) lineHeightSp = value * 1.2f
                    },
                    onLineHeightChange = { value: Float -> lineHeightSp = value },
                    onSepiaChange = { value: Boolean -> sepia = value },
                )
            }

            if (currentBook != null) {
                if (sectionCount > 0) {
                    NavigationControls(
                        state = readerState,
                        sectionIndex = sectionIndex,
                        sectionCount = sectionCount,
                        onJumpClick = { showJump = true },
                    )
                } else {
                    Text(
                        text = "No sections in this book",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    error != null -> Text(
                        text = error ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                    )
                    currentBook != null -> ReaderHost(
                        book = currentBook,
                        registry = registry,
                        state = readerState,
                        style = style,
                        highlights = highlights,
                        selectionActions = selectionActions,
                        onSelectionAction = { action: SelectionAction, selection: TextSelection ->
                            when (action.id) {
                                COPY_ACTION_ID -> {
                                    val selectedText: String = selection.selectedText
                                    scope.launch {
                                        clipboard.setClipEntry(
                                            ClipEntry(
                                                ClipData.newPlainText("ComposeReader selection", selectedText),
                                            ),
                                        )
                                        snackbarHostState.showSnackbar("Copied: $selectedText")
                                    }
                                }
                                HIGHLIGHT_ACTION_ID -> {
                                    val addedHighlights: List<TextHighlight> = selection.anchors.map { anchor ->
                                        TextHighlight(
                                            anchor = anchor,
                                            backgroundColor = Color(0x66FFC107),
                                        )
                                    }
                                    highlights = highlights + addedHighlights
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Highlighted: ${selection.selectedText}")
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    else -> Text(
                        text = "Open a file or choose a demo source",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }

    if (showJump && currentBook != null && sectionCount > 0) {
        JumpDialog(
            sectionCount = sectionCount,
            initialSection = sectionIndex,
            onDismiss = { showJump = false },
            onGo = { target: Int ->
                showJump = false
                scope.launch { readerState.goToSection(target) }
            },
        )
    }

    if (showToc && currentBook != null) {
        TocDialog(
            toc = currentBook.toc,
            onDismiss = { showToc = false },
            onSelect = { entry: TocEntry ->
                showToc = false
                scope.launch { readerState.goTo(entry.locator) }
            },
        )
    }
}

private const val COPY_ACTION_ID: String = "copy"
private const val HIGHLIGHT_ACTION_ID: String = "highlight"
