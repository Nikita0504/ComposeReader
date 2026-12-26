package com.dev.composereader.sample.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TocEntry
import kotlin.math.roundToInt

@Composable
internal fun AppearanceDialog(session: ReadingSession, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Appearance") },
        text = {
            Column {
                Text("Font size · ${session.fontSize.roundToInt()} sp")
                Slider(session.fontSize, { size ->
                    session.fontSize = size
                    session.lineHeight = session.lineHeight.coerceAtLeast(size * 1.2f)
                }, valueRange = 12f..32f)
                Text("Line height · ${session.lineHeight.roundToInt()} sp")
                Slider(session.lineHeight, { session.lineHeight = it }, valueRange = session.fontSize * 1.2f..48f)
                TextButton(onClick = { session.sepia = !session.sepia }) {
                    Text(if (session.sepia) "Use theme colors" else "Use sepia colors")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
internal fun MarksDialog(session: ReadingSession, onDismiss: () -> Unit, onJump: (Locator) -> Unit) {
    val bookmark = session.bookmark
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bookmarks and highlights") },
        text = {
            Column {
                Text(bookmark?.let { "Bookmarked section ${it.sectionIndex + 1}" } ?: "No bookmark saved")
                TextButton(onClick = session::saveBookmark) { Text("Save current position") }
                if (bookmark != null) {
                    TextButton(onClick = { onJump(bookmark) }) { Text("Go to bookmark") }
                }
                if (session.highlights.isNotEmpty()) {
                    TextButton(onClick = session::clearHighlights) { Text("Clear highlights") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
internal fun JumpDialog(
    sectionCount: Int,
    initialSection: Int,
    onDismiss: () -> Unit,
    onGo: (Int) -> Unit,
) {
    var text by remember { mutableStateOf((initialSection + 1).toString()) }
    val parsed: Int? = text.toIntOrNull()
    val valid: Boolean = parsed != null && parsed in 1..sectionCount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to section") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { value: String ->
                    text = value.filter { it.isDigit() }.take(7)
                },
                label = { Text("Section (1..$sectionCount)") },
                singleLine = true,
                isError = text.isNotEmpty() && !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val section: Int? = parsed
                    if (section != null && section in 1..sectionCount) onGo(section - 1)
                },
                enabled = valid,
            ) {
                Text("Go")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
internal fun TocDialog(
    toc: List<TocEntry>,
    onDismiss: () -> Unit,
    onSelect: (TocEntry) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Contents") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                itemsIndexed(toc, key = { index: Int, _: TocEntry -> index }) { _, entry: TocEntry ->
                    TextButton(
                        onClick = { onSelect(entry) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = entry.title, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
