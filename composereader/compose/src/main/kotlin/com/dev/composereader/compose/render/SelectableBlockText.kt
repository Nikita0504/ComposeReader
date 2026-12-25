package com.dev.composereader.compose.render

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.compose.selection.SelectionMenu
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.core.model.TextAnchor
import com.dev.composereader.core.model.TextSpan

@Composable
internal fun SelectableBlockText(
    text: String,
    spans: List<TextSpan>,
    style: TextStyle,
    highlights: List<TextHighlight>,
    selection: TextAnchor?,
    sectionIndex: Int,
    blockIndex: Int,
    state: ReaderState,
    selectionBackgroundColor: Color,
    selectionTextColor: Color,
    selectionActions: List<SelectionAction>,
    onSelectionAction: ((SelectionAction, TextAnchor) -> Unit)?,
    onLinkClick: ((String) -> Unit)?,
) {
    val annotatedText: AnnotatedString = remember(
        text,
        spans,
        highlights,
        selection,
        selectionBackgroundColor,
        selectionTextColor,
        onLinkClick,
    ) {
        buildBlockAnnotatedString(
            text = text,
            spans = spans,
            highlights = highlights,
            onLinkClick = onLinkClick,
            selection = selection,
            selectionBackgroundColor = selectionBackgroundColor,
            selectionTextColor = selectionTextColor,
        )
    }
    var layoutResult: TextLayoutResult? by remember(text) { mutableStateOf(null) }
    var coordinates: LayoutCoordinates? by remember { mutableStateOf(null) }
    var isSelecting: Boolean by remember { mutableStateOf(false) }
    val gapPx: Int = with(LocalDensity.current) { 8.dp.roundToPx() }

    val gestureModifier: Modifier = Modifier.textSelectionGestures(
        sectionIndex = sectionIndex,
        blockIndex = blockIndex,
        text = text,
        state = state,
        getLayout = { layoutResult },
        onSelectingChange = { selecting: Boolean -> isSelecting = selecting },
    )

    Box {
        Text(
            text = annotatedText,
            style = style,
            modifier = Modifier
                .onGloballyPositioned { layoutCoordinates: LayoutCoordinates ->
                    coordinates = layoutCoordinates
                }
                .then(gestureModifier),
            onTextLayout = { result: TextLayoutResult -> layoutResult = result },
        )

        val layout: TextLayoutResult? = layoutResult
        val textCoordinates: LayoutCoordinates? = coordinates
        if (selection != null &&
            !isSelecting &&
            layout != null &&
            textCoordinates != null &&
            selectionActions.isNotEmpty()
        ) {
            val bounds: IntRect? = selectionBoundsInWindow(
                anchor = selection,
                text = text,
                layout = layout,
                coordinates = textCoordinates,
            )
            if (bounds != null) {
                SelectionMenu(
                    selectionBounds = bounds,
                    actions = selectionActions,
                    gapPx = gapPx,
                    onAction = { action: SelectionAction ->
                        onSelectionAction?.invoke(action, selection)
                        state.clearSelection()
                    },
                    onDismiss = { state.clearSelection() },
                )
            }
        }
    }
}
