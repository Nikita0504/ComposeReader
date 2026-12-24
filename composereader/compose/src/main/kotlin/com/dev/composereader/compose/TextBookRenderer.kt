package com.dev.composereader.compose

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.SpanType
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TextSpan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/**
 * Renders [TextBook] sections lazily.
 *
 * @param onLinkClick Optional callback for non-http link refs (for example FB2 footnotes like `#n1`).
 */
public class TextBookRenderer(
    private val onLinkClick: ((String) -> Unit)? = null,
) : BookRenderer<TextBook> {

    override fun supports(book: Book): Boolean = book is TextBook

    @Composable
    override fun Render(
        book: TextBook,
        state: ReaderState,
        style: ReaderStyle,
        modifier: Modifier,
    ) {
        LaunchedEffect(state, book) {
            snapshotFlow {
                state.listState.firstVisibleItemIndex to state.listState.firstVisibleItemScrollOffset
            }.collectLatest { (index: Int, offset: Int) ->
                val progress: Float? = if (book.sectionCount > 0) {
                    (index + 1).toFloat() / book.sectionCount.toFloat()
                } else {
                    null
                }
                val current = state.locator
                if (current.sectionIndex != index || current.offset != offset || current.progress != progress) {
                    state.updateLocator(current.copy(sectionIndex = index, offset = offset, progress = progress))
                }
            }
        }

        val bookId: Int = remember(book) { System.identityHashCode(book) }

        SelectionContainer(modifier = modifier.fillMaxSize()) {
            LazyColumn(
                state = state.listState,
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val coverRef: String? = book.metadata.coverImageRef
                if (coverRef != null) {
                    item(key = "cover:$coverRef") {
                        BookImage(book = book, ref = coverRef, alt = "Cover")
                    }
                }

                items(count = book.sectionCount, key = { index: Int -> index }) { index: Int ->
                    val blocks: List<TextBlock>? by produceState<List<TextBlock>?>(null, book, bookId, index) {
                        value = loadSection(book = book, bookId = bookId, index = index, state = state)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val sectionBlocks: List<TextBlock>? = blocks
                        if (sectionBlocks == null) {
                            SectionPlaceholder(index = index)
                        } else {
                            sectionBlocks.forEachIndexed { blockIndex: Int, block: TextBlock ->
                                val isDuplicateCover: Boolean = coverRef != null && index == 0 && blockIndex == 0 &&
                                    block is TextBlock.Image && block.ref == coverRef
                                if (!isDuplicateCover) {
                                    BlockContent(book = book, block = block, style = style, onLinkClick = onLinkClick)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun loadSection(
        book: TextBook,
        bookId: Int,
        index: Int,
        state: ReaderState,
    ): List<TextBlock> {
        val cached: List<TextBlock>? = state.cachedSection(bookId = bookId, sectionIndex = index)
        if (cached != null) return cached

        val blocks: List<TextBlock> = withContext(Dispatchers.IO) { book.loadSection(index) }
        state.putSection(bookId = bookId, sectionIndex = index, blocks = blocks)
        return blocks
    }
}

@Composable
private fun SectionPlaceholder(index: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp),
    ) {
        Text(
            text = "Loading section ${index + 1}...",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BlockContent(book: TextBook, block: TextBlock, style: ReaderStyle, onLinkClick: ((String) -> Unit)?) {
    when (block) {
        is TextBlock.Paragraph -> {
            val text: AnnotatedString = remember(block.text, block.spans, onLinkClick) {
                toAnnotatedString(block.text, block.spans, onLinkClick)
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = style.fontSize,
                    lineHeight = style.lineHeight,
                    color = style.textColor.takeIf { it != Color.Unspecified }
                        ?: MaterialTheme.colorScheme.onBackground,
                ),
            )
        }

        is TextBlock.Heading -> {
            val headingStyle = when (block.level) {
                1 -> MaterialTheme.typography.headlineMedium
                2 -> MaterialTheme.typography.headlineSmall
                3 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            }
            Text(
                text = block.text,
                style = headingStyle.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = style.textColor.takeIf { it != Color.Unspecified }
                        ?: MaterialTheme.colorScheme.onBackground,
                ),
            )
        }

        is TextBlock.Image -> BookImage(book = book, ref = block.ref, alt = block.alt)
    }
}

@Composable
private fun BookImage(book: TextBook, ref: String, alt: String?) {
    val bitmap: ImageBitmap? by produceState<ImageBitmap?>(initialValue = null, book, ref) {
        value = loadImageBitmap(book = book, ref = ref)
    }
    val imageBitmap: ImageBitmap? = bitmap
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = alt,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp),
        )
    } else {
        Text(
            text = alt ?: "[Image]",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private suspend fun loadImageBitmap(book: TextBook, ref: String): ImageBitmap? = withContext(Dispatchers.Default) {
    val bytes: ByteArray = book.loadResource(ref) ?: return@withContext null
    decodeImageBitmap(bytes)
}

private fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val srcWidth: Int = bounds.outWidth
    val srcHeight: Int = bounds.outHeight
    if (srcWidth <= 0 || srcHeight <= 0) return null

    val options = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(srcWidth = srcWidth, srcHeight = srcHeight, maxSize = 2048)
    }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    return bitmap.asImageBitmap()
}

private fun calculateInSampleSize(srcWidth: Int, srcHeight: Int, maxSize: Int): Int {
    var sample: Int = 1
    var width: Int = srcWidth
    var height: Int = srcHeight
    while (width / 2 > maxSize || height / 2 > maxSize) {
        sample *= 2
        width /= 2
        height /= 2
    }
    return sample
}

private fun toAnnotatedString(text: String, spans: List<TextSpan>, onLinkClick: ((String) -> Unit)?): AnnotatedString =
    buildAnnotatedString {
        append(text)
        for (span: TextSpan in spans) {
            val spanStyle: SpanStyle = when (span.type) {
                SpanType.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
                SpanType.Italic -> SpanStyle(fontStyle = FontStyle.Italic)
                SpanType.Link -> SpanStyle(color = Color(0xFF1565C0), textDecoration = TextDecoration.Underline)
                SpanType.Strikethrough -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            }
            val start: Int = span.start.coerceIn(0, text.length)
            val end: Int = span.end.coerceIn(start, text.length)
            if (end <= start) continue

            val href: String? = span.href
            if (span.type == SpanType.Link && href != null) {
                if (href.startsWith("http://") || href.startsWith("https://")) {
                    addLink(LinkAnnotation.Url(href, styles = TextLinkStyles(style = spanStyle)), start, end)
                } else {
                    addLink(
                        LinkAnnotation.Clickable(
                            tag = href,
                            styles = TextLinkStyles(style = spanStyle),
                            linkInteractionListener = { onLinkClick?.invoke(href) },
                        ),
                        start,
                        end,
                    )
                }
            } else {
                addStyle(spanStyle, start, end)
            }
        }
    }


