package com.dev.composereader.sample.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun ReadingNavigation(session: ReadingSession, onJump: () -> Unit, onMarks: () -> Unit) {
    val scope = rememberCoroutineScope()
    val state = session.readerState
    val count = session.book.sectionCount
    val index = state.currentSectionIndex.coerceIn(0, count - 1)
    val progress = (state.locator.progress ?: 0f).coerceIn(0f, 1f)

    Surface(tonalElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Text(
                "Section ${index + 1} of $count · ${(progress * 100).roundToInt()}%",
                modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                style = MaterialTheme.typography.labelMedium,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(
                    onClick = { scope.launch { state.previousSection() } },
                    enabled = state.sectionCount > 0 && index > 0,
                ) { Text("Prev") }
                TextButton(
                    onClick = { scope.launch { state.nextSection() } },
                    enabled = state.sectionCount > 0 && index < count - 1,
                ) { Text("Next") }
                TextButton(onClick = onJump, enabled = count > 1) { Text("Jump") }
                TextButton(onClick = onMarks) { Text("Marks") }
            }
        }
    }
}
