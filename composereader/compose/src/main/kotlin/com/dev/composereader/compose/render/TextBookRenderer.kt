package com.dev.composereader.compose.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TextSelection
import kotlinx.coroutines.Dispatchers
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
        highlights: List<TextHighlight>,
        selectionActions: List<SelectionAction>,
        onSelectionAction: ((SelectionAction, TextSelection) -> Unit)?,
    ) {
        val coverRef: String? = book.metadata.coverImageRef
        val bookId: Int = remember(book) { System.identityHashCode(book) }
        val highlightsByBlock: Map<BlockKey, List<TextHighlight>> = remember(highlights) {
            groupHighlightsByBlock(highlights)
        }
        val selectionController: TextSelectionController = remember(book, bookId, state) {
            TextSelectionController(
                sectionBlocksProvider = { sectionIndex: Int ->
                    state.cachedSection(bookId = bookId, sectionIndex = sectionIndex)
                },
            )
        }

        TrackReadingPosition(book, state, selectionController, style, LocalDensity.current)
        PrefetchSections(book = book, bookId = bookId, state = state)

        val styles = style.resolveTextStyles()
        val activeSelection: TextSelection? = state.activeSelection
        val selectionAnchorsByBlock: Map<BlockKey, TextAnchor> = remember(activeSelection) {
            activeSelection?.anchors
                ?.associateBy { anchor: TextAnchor -> BlockKey(anchor.sectionIndex, anchor.blockIndex) }
                .orEmpty()
        }
        val menuBlockKey: BlockKey? = remember(activeSelection) {
            activeSelection?.anchors?.lastOrNull()?.let { anchor: TextAnchor ->
                BlockKey(sectionIndex = anchor.sectionIndex, blockIndex = anchor.blockIndex)
            }
        }
        val isScrolling: Boolean = state.listState.isScrollInProgress
        var isSelecting: Boolean by remember { mutableStateOf(false) }
        var rootCoordinates: LayoutCoordinates? by remember { mutableStateOf(null) }

        val backgroundModifier: Modifier = if (style.backgroundColor != Color.Unspecified) {
            Modifier.background(style.backgroundColor)
        } else {
            Modifier
        }
        val gestureModifier: Modifier = Modifier
            .onGloballyPositioned { coordinates: LayoutCoordinates -> rootCoordinates = coordinates }
            .textBookSelectionGestures(
                state = state,
                controller = selectionController,
                getRootCoordinates = { rootCoordinates },
                onSelectingChange = { selecting: Boolean -> isSelecting = selecting },
            )

        Box(
            modifier = modifier
                .fillMaxSize()
                .then(backgroundModifier)
                .then(gestureModifier),
        ) {
            LazyColumn(
                state = state.listState,
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coordinates: LayoutCoordinates ->
                        selectionController.updateViewport(coordinates)
                    },
                contentPadding = PaddingValues(
                    horizontal = style.horizontalPadding,
                    vertical = style.verticalPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(style.paragraphSpacing),
            ) {
                if (book.sectionCount == 0 && coverRef != null) {
                    item(key = "cover:$coverRef", contentType = "cover") {
                        BookImage(book = book, bookId = bookId, ref = coverRef, alt = "Cover")
                    }
                }

                items(
                    count = book.sectionCount,
                    key = { index: Int -> "$bookId:$index" },
                    contentType = { "section" },
                ) { index: Int ->
                    val cached: List<TextBlock>? = state.cachedSection(bookId = bookId, sectionIndex = index)
                    val blocks: List<TextBlock>? by produceState<List<TextBlock>?>(
                        initialValue = cached,
                        book,
                        bookId,
                        index,
                    ) {
                        value = cached ?: loadSection(book, bookId, index, state)
                    }

                    DisposableEffect(selectionController, index) {
                        onDispose { selectionController.sections.remove(index) }
                    }
                    Column(
                        modifier = Modifier.onGloballyPositioned { coordinates ->
                            blocks?.let { loaded ->
                                selectionController.sections[index] = SectionLayout(index, loaded, coordinates)
                            }
                        },
                        verticalArrangement = Arrangement.spacedBy(style.paragraphSpacing),
                    ) {
                        if (index == 0 && coverRef != null) {
                            BookImage(book = book, bookId = bookId, ref = coverRef, alt = "Cover")
                        }
                        val sectionBlocks: List<TextBlock>? = blocks
                        if (sectionBlocks == null) {
                            SectionPlaceholder()
                        } else {
                            sectionBlocks.forEachIndexed { blockIndex: Int, block: TextBlock ->
                                val isDuplicateCover: Boolean = coverRef != null && index == 0 && blockIndex == 0 &&
                                    block is TextBlock.Image && block.ref == coverRef
                                if (!isDuplicateCover) {
                                    val blockKey = BlockKey(sectionIndex = index, blockIndex = blockIndex)
                                    BlockContent(
                                        book = book,
                                        bookId = bookId,
                                        sectionIndex = index,
                                        blockIndex = blockIndex,
                                        block = block,
                                        highlights = highlightsByBlock[blockKey].orEmpty(),
                                        activeSelection = selectionAnchorsByBlock[blockKey],
                                        showSelectionMenu = blockKey == menuBlockKey &&
                                            !isScrolling &&
                                            !isSelecting,
                                        selectionController = selectionController,
                                        state = state,
                                        selectionTextColor = style.selectionTextColor,
                                        selectionActions = selectionActions,
                                        onSelectionAction = onSelectionAction,
                                        styles = styles,
                                        onLinkClick = onLinkClick,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SelectionHandlesOverlay(
                selection = activeSelection,
                controller = selectionController,
                handleColor = styles.selection.copy(alpha = 1f),
                listState = state.listState,
            )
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
private fun SectionPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        Text(
            text = "…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
