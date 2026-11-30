package com.analogy.clipdeck.ui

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.android.trueskate.TrueSkateThumbnailCache
import com.analogy.clipdeck.sdk.core.trueskate.CrewMessage

@Composable
fun ChatScreen(
    viewModel: ClipDeckViewModel,
    thumbnails: TrueSkateThumbnailCache,
) {
    val messages by viewModel.chat.collectAsStateWithLifecycle()
    val pending by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "True Skate Crew Chat",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(12.dp),
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                CrewMessageRow(message, thumbnails, viewModel)
            }
        }
        pending?.let { clip ->
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("Attached: ${clip.displayName}", modifier = Modifier.weight(1f))
                Button(onClick = { viewModel.clearAttachment() }) { Text("Remove") }
            }
        }
        Row(modifier = Modifier.padding(12.dp)) {
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Message the crew") },
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { viewModel.openPicker(PickerTarget.Chat) }) { Text("Clip") }
            Button(onClick = {
                viewModel.sendChat(text)
                text = ""
            }) { Text("Send") }
        }
    }
}

@Composable
private fun CrewMessageRow(
    message: CrewMessage,
    thumbnails: TrueSkateThumbnailCache,
    viewModel: ClipDeckViewModel,
) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text("${message.author}:", style = MaterialTheme.typography.labelMedium)
            if (message.text.isNotBlank()) {
                Text(message.text, style = MaterialTheme.typography.bodyMedium)
            }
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
