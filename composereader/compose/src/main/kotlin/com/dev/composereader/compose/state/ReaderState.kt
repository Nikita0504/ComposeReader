package com.dev.composereader.compose.state

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextSelection

/**
 * Mutable UI state for a reader session.
 *
 * The state owns the current [locator] and the underlying [listState]. Persist
 * [locator] per book (for example with [Saver] keyed by a stable book identifier);
 * [Locator.offset] is a character offset independent of text layout.
 */
@Stable
public class ReaderState(
    initialLocator: Locator = Locator(),
    initialListState: LazyListState? = null,
) {
    /** Scroll state used by the section list. */
    public val listState: LazyListState = initialListState ?: LazyListState(
        firstVisibleItemIndex = initialLocator.sectionIndex,
    )

    /** Current reading position. */
    public var locator: Locator by mutableStateOf(initialLocator)
        private set

    /**
     * Current active text selection in model coordinates, or `null` when nothing
     * is selected.
     *
     * The selection can span multiple blocks in a section (and adjacent loaded
     * sections), with one [TextAnchor] segment per block. This is transient UI
     * state: it is updated by the text renderer while the user selects text and
     * is cleared by [clearSelection], tapping the selected text, navigation, or
     * a new book binding. User scrolling keeps the selection so handles and the
     * action menu follow the selected text. It is not persisted by [Saver];
     * persistent annotations belong to the application and are passed back as
     * highlights.
     */
    public var activeSelection: TextSelection? by mutableStateOf(null)
        private set

    /** Number of sections in the attached book, or `0` when no book is attached. */
    public val sectionCount: Int
        get() = boundSectionCount

    /** Section index of the current [locator]. */
    public val currentSectionIndex: Int
        get() = locator.sectionIndex

    private var boundSectionCount: Int by mutableStateOf(0)
    internal var pendingPosition: Locator? by mutableStateOf(null)

    internal val sectionCache: LinkedHashMap<SectionKey, List<TextBlock>> =
        LinkedHashMap<SectionKey, List<TextBlock>>(MAX_CACHED_SECTIONS, 0.75f, true)

    /**
     * Updates the current reading position.
     */
    public fun updateLocator(locator: Locator) {
        this.locator = locator
    }

    /**
     * Clears the current [activeSelection].
     */
    public fun clearSelection() {
        activeSelection = null
    }

    internal fun updateSelection(selection: TextSelection?) {
        activeSelection = selection
    }

    /**
     * Jumps to the section at [sectionIndex] and resets the in-section offset.
     *
     * Requires [ReaderHost] to be attached to a book.
     *
     * @throws IllegalStateException when no book is attached.
     * @throws IllegalArgumentException when [sectionIndex] is out of bounds.
     */
    public suspend fun goToSection(sectionIndex: Int) {
        requireBook()
        require(sectionIndex in 0 until boundSectionCount) {
            "Section index out of bounds: $sectionIndex"
        }
        scrollTo(sectionIndex = sectionIndex, offset = 0)
    }

    /**
     * Jumps to the line containing the requested character once its section is laid out.
     *
     * Requires [ReaderHost] to be attached to a book.
     *
     * @throws IllegalStateException when no book is attached.
     * @throws IllegalArgumentException when [locator]'s section index is out of bounds.
     */
    public suspend fun goTo(locator: Locator) {
        requireBook()
        require(locator.sectionIndex in 0 until boundSectionCount) {
            "Section index out of bounds: ${locator.sectionIndex}"
        }
        scrollTo(sectionIndex = locator.sectionIndex, offset = locator.offset.coerceAtLeast(0))
    }

    /**
     * Jumps to the next section. Returns `false` when already at the last section
     * or no book is attached.
     */
    public suspend fun nextSection(): Boolean {
        if (boundSectionCount <= 0) return false
        val current: Int = currentSectionIndex.coerceIn(0, boundSectionCount - 1)
        if (current >= boundSectionCount - 1) return false
        goToSection(current + 1)
        return true
    }

    /**
     * Jumps to the previous section. Returns `false` when already at the first section
     * or no book is attached.
     */
    public suspend fun previousSection(): Boolean {
        if (boundSectionCount <= 0) return false
        val current: Int = currentSectionIndex.coerceIn(0, boundSectionCount - 1)
        if (current <= 0) return false
        goToSection(current - 1)
        return true
    }

    internal fun bindBook(sectionCount: Int) {
        boundSectionCount = sectionCount.coerceAtLeast(0)
        clearSelection()
    }

    internal fun unbindBook() {
        pendingPosition = null
        clearSectionCache()
        boundSectionCount = 0
        clearSelection()
    }

    private fun requireBook() {
        check(boundSectionCount > 0) { "ReaderState is not attached to a book" }
    }

    private suspend fun scrollTo(sectionIndex: Int, offset: Int) {
        clearSelection()
        val target = Locator(sectionIndex, offset, sectionIndex.toFloat() / boundSectionCount)
        pendingPosition = target
        updateLocator(target)
        listState.scrollToItem(sectionIndex)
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
        private const val MAX_CACHED_SECTIONS: Int = 12

        /**
         * Saves and restores [ReaderState] across configuration changes.
         */
        public val Saver: Saver<ReaderState, Any> = listSaver(
            save = { state -> listOf(state.locator.sectionIndex, state.locator.offset) },
            restore = { values: List<Int> ->
                // Legacy four-element snapshots stored pixel offsets.
                ReaderState(Locator(values[0], if (values.size == 2) values[1] else 0))
            },
        )
    }
}
