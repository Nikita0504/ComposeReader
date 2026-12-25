package com.dev.composereader.compose.selection

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

@Composable
internal fun SelectionMenu(
    selectionBounds: IntRect,
    actions: List<SelectionAction>,
    gapPx: Int,
    onAction: (SelectionAction) -> Unit,
) {
    if (actions.isEmpty()) return
    Popup(
        popupPositionProvider = SelectionMenuPositionProvider(
            selectionBounds = selectionBounds,
            gapPx = gapPx,
        ),
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (action: SelectionAction in actions) {
                    TextButton(
                        onClick = { onAction(action) },
                        enabled = action.enabled,
                    ) {
                        Text(text = action.label, maxLines = 1)
                    }
                }
            }
        }
    }
}
