package com.dev.composereader.compose.render

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.Density
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

@Composable
internal fun TrackReadingPosition(
    book: TextBook,
    state: ReaderState,
    controller: TextSelectionController,
    style: ReaderStyle,
    density: Density,
) {
    val list = state.listState
    val width = remember(list) { derivedStateOf { list.layoutInfo.viewportSize.width } }.value
    val currentLayout = remember(list, controller) {
        derivedStateOf { controller.layout(list.firstVisibleItemIndex) }
    }
    LaunchedEffect(book, state, controller, style, density, width) {
        if (book.sectionCount == 0 || width == 0) return@LaunchedEffect
        snapshotFlow { state.pendingPosition }
            .filterNotNull()
            .onStart { emit(state.pendingPosition ?: state.locator) }
            .collectLatest { target ->
                val index = target.sectionIndex.coerceIn(0, book.sectionCount - 1)
                if (index != list.firstVisibleItemIndex || target.offset > 0) {
                    if (index != list.firstVisibleItemIndex) list.scrollToItem(index)
                    // Wait for text measurement, never scroll by a placeholder's height.
                    withFrameNanos { }
                    val layout = snapshotFlow { controller.layout(index) }.filterNotNull().first()
                    list.scrollToItem(index, layout.scrollAt(target.offset))
                }
                if (state.pendingPosition == target) state.pendingPosition = null
                snapshotFlow {
                    if (state.pendingPosition != null) return@snapshotFlow null
                    val visible = list.firstVisibleItemIndex
                    val layout = currentLayout.value ?: return@snapshotFlow null
                    val offset = layout.characterAt(list.firstVisibleItemScrollOffset)
                    val fraction = offset.toFloat() / layout.length.coerceAtLeast(1)
                    val progress = if (!list.canScrollForward && list.canScrollBackward) {
                        1f
                    } else {
                        (visible + fraction) / book.sectionCount
                    }
                    Locator(visible, offset, progress)
                }.filterNotNull().collect { state.updateLocator(it) }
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

private const val PREFETCH_SECTIONS: Int = 2
