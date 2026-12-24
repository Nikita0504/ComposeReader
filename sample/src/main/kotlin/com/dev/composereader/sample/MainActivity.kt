package com.dev.composereader.sample

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dev.composereader.compose.ReaderHost
import com.dev.composereader.compose.ReaderRegistry
import com.dev.composereader.compose.ReaderState
import com.dev.composereader.compose.TextBookRenderer
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.text.fb2.Fb2CacheKey
import com.dev.composereader.text.fb2.Fb2Opener
import com.dev.composereader.text.txt.TxtOpener
import java.io.InputStream
import kotlinx.coroutines.launch

public class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val registry = remember {
                ReaderRegistry(
                    openers = listOf(
                        TxtOpener(sectionSizeBytes = 512),
                        Fb2Opener(cacheRoot = context.cacheDir, cacheKeyOf = ::cacheKeyOf),
                    ),
                    renderers = listOf(TextBookRenderer()),
                )
            }

            var format by rememberSaveable { mutableStateOf(DemoFormat.Fb2) }
            var selectedUriString by rememberSaveable { mutableStateOf<String?>(null) }
            val selectedUri: Uri? = remember(selectedUriString) {
                selectedUriString?.let(Uri::parse)
            }
            var book by remember { mutableStateOf<Book?>(null) }
            var error by remember { mutableStateOf<String?>(null) }
            val readerState = rememberSaveable(format, selectedUriString, saver = ReaderState.Saver) {
                ReaderState()
            }
            val scope = rememberCoroutineScope()

            val pickLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.GetContent(),
            ) { uri: Uri? ->
                selectedUriString = uri?.toString()
                if (uri != null) {
                    format = formatFromName(uri.displayName(context))
                }
            }

            LaunchedEffect(format, selectedUriString) {
                val previous = book
                book = null
                previous?.close()
                error = null

                try {
                    val source = currentSource(context, format, selectedUri)
                    book = registry.open(source)
                } catch (throwable: Throwable) {
                    error = throwable.message ?: "Failed to open book"
                }
            }

            DisposableEffect(book) {
                onDispose { book?.close() }
            }

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = {
                    TopAppBar(
                        title = { Text(text = book?.metadata?.title ?: "ComposeReader Sample") },
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    val currentBook = book
                    val sectionCount = currentBook?.sectionCount ?: 0
                    val sectionIndex = readerState.locator.sectionIndex

                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(onClick = { pickLauncher.launch("*/*") }) {
                            Text("Open file")
                        }

                        Spacer(Modifier.size(8.dp))

                        Button(
                            onClick = {
                                selectedUriString = null
                                format = DemoFormat.Txt
                            },
                            //enabled = selectedUri != null || format != DemoFormat.Txt,
                        ) {
                            Text("TXT demo")
                        }

                        Spacer(Modifier.size(8.dp))

                        Button(
                            onClick = {
                                selectedUriString = null
                                format = DemoFormat.Fb2
                            },
                            //enabled = selectedUri != null || format != DemoFormat.Fb2,
                        ) {
                            Text("FB2 demo")
                        }
                    }

                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Section ${sectionIndex + 1}/$sectionCount")

                        Spacer(Modifier.weight(1f))

                        Button(
                            onClick = {
                                scope.launch {
                                    readerState.listState.animateScrollToItem(sectionIndex + 1)
                                }
                            },
                            enabled = sectionCount > 1 && sectionIndex < sectionCount - 1,
                        ) {
                            Text("Next")
                        }
                    }

                    if (error != null) {
                        Text(
                            text = error ?: "",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }

                    if (currentBook != null) {
                        ReaderHost(
                            book = currentBook,
                            registry = registry,
                            state = readerState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

private enum class DemoFormat {
    Txt,
    Fb2,
}

private fun currentSource(
    context: Context,
    format: DemoFormat,
    uri: Uri?,
): BookSource {
    if (uri != null) {
        val columns = context.contentResolver.query(uri, null, null, null, null)
        val info = columns?.use { cursor ->
            if (!cursor.moveToFirst()) {
                null
            } else {
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val modifiedIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L
                val modified = if (modifiedIndex >= 0 && !cursor.isNull(modifiedIndex)) cursor.getLong(modifiedIndex) else 0L
                size to modified
            }
        }
        return UriBookSource(
            context = context,
            uri = uri,
            name = uri.displayName(context),
            size = info?.first ?: 0L,
            lastModified = info?.second ?: 0L,
        )
    }

    return when (format) {
        DemoFormat.Txt -> BookSource.BytesSource(
            name = "demo.txt",
            bytes = demoText.toByteArray(),
        )

        DemoFormat.Fb2 -> BookSource.BytesSource(
            name = "demo.fb2",
            bytes = demoFb2.toByteArray(),
        )
    }
}

private fun formatFromName(name: String?): DemoFormat {
    return if (name?.endsWith(".fb2", ignoreCase = true) == true) {
        DemoFormat.Fb2
    } else {
        DemoFormat.Txt
    }
}

private class UriBookSource(
    private val context: Context,
    private val uri: Uri,
    override val name: String?,
    val size: Long,
    val lastModified: Long,
) : BookSource {
    val id: String = uri.toString()

    override fun open(): InputStream {
        return context.contentResolver.openInputStream(uri)
            ?: error("Cannot open $uri")
    }
}

private fun cacheKeyOf(source: BookSource): Fb2CacheKey = when (source) {
    is UriBookSource -> Fb2CacheKey(source.id, source.size, source.lastModified)
    is BookSource.BytesSource -> Fb2CacheKey(source.name ?: "memory", source.bytes.size.toLong(), 0L)
    else -> Fb2CacheKey(source.name ?: "unknown", 0L, 0L)
}

private fun Uri.displayName(context: Context): String? {
    val cursor = context.contentResolver.query(this, null, null, null, null)
    cursor?.use {
        val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && it.moveToFirst()) {
            return it.getString(index)
        }
    }
    return lastPathSegment
}

private val demoText = """
    ComposeReader TXT demo

    This file is an in-memory string defined at the bottom of MainActivity.kt.
    It is not read from disk. Press "Open file" to load a real .txt or .fb2 file
    from your device through the Storage Access Framework.

    The TXT opener indexes byte offsets once and then loads one section on demand.
    The demo uses 512-byte sections so that a small text is split into several parts.
    A production TXT opener would use the default 64 KiB section size.

    Section 1 starts here. Each paragraph below is separated by a blank line, and those
    blank lines are used as safe section boundaries. UTF-8 and windows-1251 characters
    are never split in the middle because boundaries are placed after newline bytes.

    Paragraph 2. If you press Next, the list jumps directly to the next section by index.
    The renderer does not load all sections first; it asks the book for one section at a time.

    Paragraph 3. The section counter under the buttons comes from ReaderState.locator.
    The locator is updated from the first visible item of the LazyColumn, so it is
    independent of font size and page breaks.

    Paragraph 4. A small LRU cache keeps the most recent five sections. Older sections
    are dropped, so memory usage does not grow with the number of sections in the book.

    Paragraph 5. TextBook is still the shared model for both TXT and FB2. The Compose
    module only knows how to render sections; parsers know how to produce them.

    Paragraph 6. BookSource is intentionally not sealed. That is why this sample can
    define UriBookSource outside core-model and still use the same ReaderRegistry.

    Paragraph 7. The FB2 demo below is also an inline string. It exercises metadata,
    chapter headings, bold, italic, strikethrough and link spans.

    Paragraph 8. Try switching between TXT demo, FB2 demo and a real file. The reader
    state is recreated for every source, so the section counter always starts from one.

    Paragraph 9. If a file cannot be opened, the error is shown instead of crashing the app.
    Unsupported extensions are rejected by canOpen() before any parsing starts.

    Paragraph 10. The next paragraphs only exist to make the section index visible.
    Watch the Section x/y label while scrolling and pressing Next.

    Paragraph 11. Random access is the important idea here: open once, build an index,
    then seek to the requested section instead of reading the whole book again.

    Paragraph 12. For very large books the index should be cached on disk with a file size,
    modification date or hash. That is not implemented in this prototype.

    Paragraph 13. TXT has no real table of contents, so the opener creates TocEntry values
    named Section 1, Section 2 and so on. FB2 uses real section titles.

    Paragraph 14. windows-1251 can be supported by passing Charset.forName("windows-1251")
    to TxtOpener. UTF-16 is not supported by this byte-offset index.

    Paragraph 15. Pagination via TextMeasurer can be added later inside a section.
    Page numbers would remain approximate until the whole section has been measured.

    Paragraph 16. The parser modules stay pure JVM. There is no Android or Compose code
    in core-model, txt or fb2.

    Paragraph 17. The sample is intentionally simple: no view model, no navigation, no
    dependency injection. It only wires openers, renderer, state and host manually.

    Paragraph 18. The Next button uses LazyListState.animateScrollToItem, which proves
    that jumping to a section works without loading preceding sections.

    Paragraph 19. The renderer shows a short loading label while a section is produced.
    In a real app this could be a placeholder with the exact height of the section.

    Paragraph 20. This is the end of the generated TXT demo content.
""".trimIndent()

private val demoFb2 = """
    <?xml version="1.0" encoding="utf-8"?>
    <FictionBook xmlns="http://www.fictionbook.org/FictionBook2.0">
      <description>
        <title-info>
          <book-title>Demo FB2 Book</book-title>
          <author>
            <first-name>Jane</first-name>
            <last-name>Doe</last-name>
          </author>
        </title-info>
      </description>
      <body>
        <section>
          <title><p>Chapter One</p></title>
          <p>Hello from the first FB2 section.</p>
          <p>This paragraph has <strong>bold</strong>, <emphasis>italic</emphasis>,
          <strikethrough>struck</strikethrough> and <a href="https://example.com">link</a> spans.</p>
          <p>The FB2 parser is a small pure-Kotlin tokenizer, so it works on Android where
          StAX is unavailable.</p>
        </section>
        <section>
          <title><p>Chapter Two</p></title>
          <p>Sections are loaded by index. The prototype parses once and keeps blocks in memory.</p>
          <p>The same reader UI works for TXT and FB2 because both openers return TextBook.</p>
        </section>
        <section>
          <title><p>Chapter Three</p></title>
          <p>A third section makes the section counter easier to verify with the Next button.</p>
        </section>
      </body>
    </FictionBook>
""".trimIndent()
