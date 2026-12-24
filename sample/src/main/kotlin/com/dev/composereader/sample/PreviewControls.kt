package com.dev.composereader.sample

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.core.model.TocEntry
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun NavigationControls(
    state: ReaderState,
    sectionIndex: Int,
    sectionCount: Int,
    onJumpClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var sliderPosition: Float? by remember(state, sectionCount) { mutableStateOf(null) }
    val maxIndex: Int = (sectionCount - 1).coerceAtLeast(1)
    val sliderValue: Float = (sliderPosition ?: sectionIndex.toFloat()).coerceIn(0f, maxIndex.toFloat())
    val progress: Float = (state.locator.progress ?: 0f).coerceIn(0f, 1f)

    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { scope.launch { state.previousSection() } },
                enabled = sectionCount > 1 && sectionIndex > 0,
            ) {
                Text("Prev")
            }
            Spacer(Modifier.size(8.dp))
            OutlinedButton(
                onClick = { scope.launch { state.nextSection() } },
                enabled = sectionCount > 1 && sectionIndex < sectionCount - 1,
            ) {
                Text("Next")
            }
            Spacer(Modifier.weight(1f))
            Text("Section ${sectionIndex + 1} / $sectionCount")
        }

        Slider(
            value = sliderValue,
            onValueChange = { value: Float -> sliderPosition = value },
            onValueChangeFinished = {
                val target: Int = (sliderPosition ?: sectionIndex.toFloat())
                    .roundToInt()
                    .coerceIn(0, sectionCount - 1)
                sliderPosition = null
                scope.launch { state.goToSection(target) }
            },
            valueRange = 0f..maxIndex.toFloat(),
            enabled = sectionCount > 1,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Progress ${(progress * 100f).roundToInt()}%")
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onJumpClick,
                enabled = sectionCount > 1,
            ) {
                Text("Jump...")
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun StylePanel(
    fontSizeSp: Float,
    lineHeightSp: Float,
    sepia: Boolean,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onSepiaChange: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
        Text("ReaderStyle")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Font", modifier = Modifier.width(72.dp))
            Slider(
                value = fontSizeSp,
                onValueChange = onFontSizeChange,
                valueRange = 12f..32f,
                modifier = Modifier.weight(1f),
            )
            Text("${fontSizeSp.roundToInt()}", modifier = Modifier.width(32.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Line", modifier = Modifier.width(72.dp))
            Slider(
                value = lineHeightSp,
                onValueChange = onLineHeightChange,
                valueRange = 18f..48f,
                modifier = Modifier.weight(1f),
            )
            Text("${lineHeightSp.roundToInt()}", modifier = Modifier.width(32.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sepia", modifier = Modifier.width(72.dp))
            Switch(checked = sepia, onCheckedChange = onSepiaChange)
        }
    }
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
