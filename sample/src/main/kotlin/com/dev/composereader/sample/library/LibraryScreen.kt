package com.dev.composereader.sample.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dev.composereader.sample.data.ReadingSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryScreen(
    currentTitle: String?,
    onResume: () -> Unit,
    onOpen: (ReadingSource) -> Unit,
    onChooseFile: () -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Library") }) }) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (currentTitle != null) {
                BookCard("Continue reading", currentTitle, onResume)
            }
            Text("Demo books", style = MaterialTheme.typography.titleMedium)
            BookCard("Plain text", "TXT sections and reading progress") { onOpen(ReadingSource.Txt) }
            BookCard("FB2 book", "Contents, formatting and internal links") { onOpen(ReadingSource.Fb2) }
            BookCard("TXT + FB2 collection", "Read both documents as one book") { onOpen(ReadingSource.Collection) }
            Button(onClick = onChooseFile, modifier = Modifier.fillMaxWidth()) { Text("Open TXT or FB2 file") }
        }
    }
}

@Composable
private fun BookCard(title: String, description: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
