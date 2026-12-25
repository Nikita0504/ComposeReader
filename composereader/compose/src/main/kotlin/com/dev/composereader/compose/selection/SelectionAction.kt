package com.dev.composereader.compose.selection

import androidx.compose.runtime.Immutable

/**
 * An application-defined action shown in the text selection menu.
 *
 * The library only renders the action and reports it back through
 * `onSelectionAction`; it does not assign behaviour to [id] or [label].
 * Applications decide what an action does, for example copying to the
 * clipboard, adding a highlight, opening a note editor, or sharing.
 *
 * @property id Stable application identifier used to distinguish actions.
 * Must not be blank.
 * @property label User-visible label for the action. Must not be blank.
 * @property enabled Whether the action can currently be triggered.
 */
@Immutable
public data class SelectionAction(
    val id: String,
    val label: String,
    val enabled: Boolean = true,
) {
    init {
        require(id.isNotBlank()) { "SelectionAction id must not be blank" }
        require(label.isNotBlank()) { "SelectionAction label must not be blank" }
    }
}
