package com.dev.composereader.compose.render

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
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
import com.dev.composereader.core.model.TextSelection
import com.dev.composereader.core.model.TextSpan

@Composable
internal fun SelectableBlockText(
    text: String,
    spans: List<TextSpan>,
    style: TextStyle,
    highlights: List<TextHighlight>,
    selection: TextAnchor?,
    showSelectionMenu: Boolean,
    sectionIndex: Int,
    blockIndex: Int,
    state: ReaderState,
    controller: TextSelectionController,
    selectionBackgroundColor: Color,
    selectionTextColor: Color,
    selectionActions: List<SelectionAction>,
    onSelectionAction: ((SelectionAction, TextSelection) -> Unit)?,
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
    val blockKey: BlockKey = remember(sectionIndex, blockIndex) {
        BlockKey(sectionIndex = sectionIndex, blockIndex = blockIndex)
    }

    DisposableEffect(controller, blockKey) {
        onDispose { controller.removeBlock(blockKey) }
    }
    SideEffect {
        val layout: TextLayoutResult? = layoutResult
        val layoutCoordinates: LayoutCoordinates? = coordinates
        if (layout != null && layoutCoordinates != null) {
            controller.updateBlock(
                RenderedTextBlock(
                    key = blockKey,
                    text = text,
                    layout = layout,
                    coordinates = layoutCoordinates,
                ),
            )
        } else {
            controller.removeBlock(blockKey)
        }
    }

    val gestureModifier: Modifier = Modifier.textSelectionGestures(
        key = blockKey,
        text = text,
        state = state,
        controller = controller,
        getLayout = { layoutResult },
        getCoordinates = { coordinates },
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
        if (showSelectionMenu &&
            selection != null &&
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
                        val fullSelection: TextSelection? = state.activeSelection
                        if (fullSelection != null) {
                            onSelectionAction?.invoke(action, fullSelection)
                        }
                        state.clearSelection()
                    },
                    onDismiss = { state.clearSelection() },
                )
            }
        }
    }
}
