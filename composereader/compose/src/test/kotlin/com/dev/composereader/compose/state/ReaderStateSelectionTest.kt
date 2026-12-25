package com.dev.composereader.compose.state

import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

public class ReaderStateSelectionTest {

    @Test
    public fun `active selection can be set and cleared`() {
        val state = ReaderState()
        val selection = TextSelection(
            listOf(
                TextAnchor(
                    sectionIndex = 1,
                    blockIndex = 2,
                    start = 3,
                    end = 8,
                    selectedText = "hello",
                ),
            ),
        )

        assertNull(state.activeSelection)
        state.updateSelection(selection)
        assertEquals(selection, state.activeSelection)
        state.clearSelection()
        assertNull(state.activeSelection)
    }

    @Test
    public fun `unbind clears active selection`() {
        val state = ReaderState()
        val selection = TextSelection(
            listOf(
                TextAnchor(
                    sectionIndex = 0,
                    blockIndex = 0,
                    start = 0,
                    end = 1,
                    selectedText = "a",
                ),
            ),
        )
        state.updateSelection(selection)

        state.unbindBook()

        assertNull(state.activeSelection)
    }
}
