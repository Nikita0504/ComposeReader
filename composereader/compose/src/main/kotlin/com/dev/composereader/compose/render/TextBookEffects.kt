package com.dev.composereader.compose.render

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext

@Composable
internal fun TrackReadingPosition(
    book: TextBook,
    state: ReaderState,
) {
    LaunchedEffect(state, book) {
        snapshotFlow {
            val listState = state.listState
            val rawIndex: Int = listState.firstVisibleItemIndex
            val maxIndex: Int = (book.sectionCount - 1).coerceAtLeast(0)
            val sectionIndex: Int = if (book.sectionCount == 0) {
                0
            } else {
                rawIndex.coerceIn(0, maxIndex)
            }
            val progress: Float? = if (book.sectionCount > 0) {
                (sectionIndex + 1).toFloat() / book.sectionCount.toFloat()
            } else {
                null
            }
            ScrollPosition(
                sectionIndex = sectionIndex,
                offset = listState.firstVisibleItemScrollOffset,
                progress = progress,
            )
        }
            .distinctUntilChanged()
            .collectLatest { position: ScrollPosition ->
                val current: Locator = state.locator
                if (current.sectionIndex == position.sectionIndex) {
                    delay(LOCATOR_SETTLE_DELAY_MS)
                }
                val latest: Locator = state.locator
                if (latest.sectionIndex != position.sectionIndex ||
                    latest.offset != position.offset ||
                    latest.progress != position.progress
                ) {
                    state.updateLocator(
                        Locator(
                            sectionIndex = position.sectionIndex,
                            offset = position.offset,
                            progress = position.progress,
                        ),
                    )
                }
            }
    }
}

@Composable
internal fun PrefetchSections(
    book: TextBook,
    bookId: Int,
    state: ReaderState,
) {
    LaunchedEffect(state, book, bookId) {
        snapshotFlow {
            val visible = state.listState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty() || book.sectionCount == 0) {
                null
            } else {
                val maxIndex: Int = book.sectionCount - 1
                val first: Int = visible.first().index.coerceIn(0, maxIndex)
                val last: Int = visible.last().index.coerceIn(0, maxIndex)
                first..last
            }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collectLatest { visibleRange: IntRange ->
                val targets: List<Int> = buildList {
                    for (distance in 1..PREFETCH_SECTIONS) {
                        val before: Int = visibleRange.first - distance
                        val after: Int = visibleRange.last + distance
                        if (before >= 0) add(before)
                        if (after < book.sectionCount) add(after)
                    }
                }
                for (target: Int in targets) {
                    if (state.cachedSection(bookId = bookId, sectionIndex = target) != null) continue
                    val blocks: List<TextBlock> = withContext(Dispatchers.IO) { book.loadSection(target) }
                    state.putSection(bookId = bookId, sectionIndex = target, blocks = blocks)
                }
            }
    }
}

@Composable
internal fun ClearSelectionOnScroll(
    state: ReaderState,
    controller: TextSelectionController,
) {
    LaunchedEffect(state, controller) {
        snapshotFlow { state.listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling: Boolean ->
                if (scrolling && !controller.isSelecting) state.clearSelection()
            }
    }
}

private data class ScrollPosition(
    val sectionIndex: Int,
    val offset: Int,
    val progress: Float?,
)

private const val PREFETCH_SECTIONS: Int = 2

private const val LOCATOR_SETTLE_DELAY_MS: Long = 120L
