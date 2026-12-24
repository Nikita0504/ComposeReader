package com.dev.composereader.compose

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock

/**
 * Mutable UI state for a reader session.
 */
@Stable
public class ReaderState(
    initialLocator: Locator = Locator(),
    initialListState: LazyListState? = null,
) {
    /** Scroll state used by the section list. */
    public val listState: LazyListState = initialListState ?: LazyListState(
        firstVisibleItemIndex = initialLocator.sectionIndex,
        firstVisibleItemScrollOffset = initialLocator.offset,
    )

    /** Current reading position. */
    public var locator: Locator by mutableStateOf(initialLocator)
        private set

    internal val sectionCache: LinkedHashMap<SectionKey, List<TextBlock>> =
        LinkedHashMap<SectionKey, List<TextBlock>>(MAX_CACHED_SECTIONS, 0.75f, true)

    /**
     * Updates the current reading position.
     */
    public fun updateLocator(locator: Locator) {
        this.locator = locator
    }

    internal fun cachedSection(bookId: Int, sectionIndex: Int): List<TextBlock>? {
        return synchronized(sectionCache) {
            sectionCache[SectionKey(bookId = bookId, sectionIndex = sectionIndex)]
        }
    }

    internal fun putSection(bookId: Int, sectionIndex: Int, blocks: List<TextBlock>) {
        synchronized(sectionCache) {
            sectionCache[SectionKey(bookId = bookId, sectionIndex = sectionIndex)] = blocks
            while (sectionCache.size > MAX_CACHED_SECTIONS) {
                val oldest: SectionKey = sectionCache.keys.first()
                sectionCache.remove(oldest)
            }
        }
    }

    internal fun clearSectionCache() {
        synchronized(sectionCache) {
            sectionCache.clear()
        }
    }

    internal data class SectionKey(
        val bookId: Int,
        val sectionIndex: Int,
    )

    public companion object {
        private const val MAX_CACHED_SECTIONS: Int = 5

        /**
         * Saves and restores [ReaderState] across configuration changes.
         */
        public val Saver: Saver<ReaderState, Any> = listSaver(
            save = { state: ReaderState ->
                listOf(
                    state.locator.sectionIndex,
                    state.locator.offset,
                    state.listState.firstVisibleItemIndex,
                    state.listState.firstVisibleItemScrollOffset,
                )
            },
            restore = { values: List<Int> ->
                val sectionIndex: Int = values.getOrElse(0) { 0 }
                val offset: Int = values.getOrElse(1) { 0 }
                val firstVisible: Int = values.getOrElse(2) { sectionIndex }
                val firstVisibleOffset: Int = values.getOrElse(3) { offset }
                ReaderState(
                    initialLocator = Locator(sectionIndex = sectionIndex, offset = offset),
                    initialListState = LazyListState(
                        firstVisibleItemIndex = firstVisible,
                        firstVisibleItemScrollOffset = firstVisibleOffset,
                    ),
                )
            },
        )
    }
}
