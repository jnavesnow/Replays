package com.analogy.clipdeck.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.android.trueskate.TrueSkateThumbnailCache
import com.analogy.clipdeck.sdk.core.trueskate.DirectThread

@Composable
fun MessagesScreen(
    viewModel: ClipDeckViewModel,
    thumbnails: TrueSkateThumbnailCache,
) {
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val pending by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    val selected = threads.firstOrNull { it.id == selectedId }

    if (selected == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text("Direct Messages", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(12.dp))
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
                items(threads, key = { it.id }) { thread ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { selectedId = thread.id },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(thread.peer, style = MaterialTheme.typography.titleMedium)
                            Text(
                                thread.messages.lastOrNull()?.text ?: "True Skate clip attached",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { selectedId = null }) { Text("Back") }
            Text("  DM with ${selected.peer}", style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
        ) {
            items(selected.messages, key = { it.id }) { message ->
                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("${message.author}:", style = MaterialTheme.typography.labelMedium)
                        if (message.text.isNotBlank()) Text(message.text)
                        message.clip?.let { clip ->
                            TrueSkateClipCard(
                                clip = clip,
                                thumbnails = thumbnails,
                                compact = true,
                                onPlay = { viewModel.openPlayer(clip) },
                                onFavorite = { viewModel.toggleFavorite(clip.id) },
                            )
                        }
                    }
                }
            }
        }
        pending?.let { clip ->
            Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Attached: ${clip.displayName}", modifier = Modifier.weight(1f))
                Button(onClick = { viewModel.clearAttachment() }) { Text("Remove") }
            }
        }
        Row(modifier = Modifier.padding(12.dp)) {
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Write a message") },
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { viewModel.openPicker(PickerTarget.Direct(selected.id)) }) { Text("Clip") }
            Button(onClick = {
                viewModel.sendDirect(selected.id, text)
                text = ""
            }) { Text("Send") }
        }
    }
}
