package com.analogy.clipdeck.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.core.ClipItem
import com.analogy.clipdeck.sdk.core.FeedTab

@Composable
fun FeedScreen(viewModel: ClipDeckViewModel) {
    val state by viewModel.feedState.collectAsStateWithLifecycle()
    val tabs = listOf(
        FeedTab.TRENDING to "Trending",
        FeedTab.RECENT to "Recent",
        FeedTab.CURATED_HIGHLIGHTS to "Curated Highlights",
    )

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabs.indexOfFirst { it.first == state.tab }.coerceAtLeast(0)) {
            tabs.forEachIndexed { index, entry ->
                Tab(
                    selected = state.tab == entry.first,
                    onClick = { viewModel.selectTab(entry.first) },
                    text = { Text(entry.second) },
                )
            }
        }
        state.message?.let { message ->
            Text(
                text = message,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.clips, key = { it.id }) { clip ->
                ClipCard(clip = clip, viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun ClipCard(clip: ClipItem, viewModel: ClipDeckViewModel) {
    var playing by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }
    val comments by viewModel.observeComments(clip.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = clip.title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${clip.creatorName} · ${clip.durationSeconds}s · category ${clip.categoryId}",
                style = MaterialTheme.typography.bodySmall,
            )

            if (playing) {
                YouTubePlayerHost(
                    videoId = clip.videoId,
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                )
            } else {
                Button(onClick = { playing = true }) {
                    Text("Play official YouTube player")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { viewModel.toggleLike(clip.id) }) {
                    Text("🔥 ${clip.likeCount}")
                }
                TextButton(onClick = { showComments = !showComments }) {
                    Text("Comments (${clip.commentCount})")
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { viewModel.flag(clip.id) }) {
                    Text("[Flag Off-Topic]")
                }
                TextButton(onClick = { viewModel.blockCreator(clip.creatorId) }) {
                    Text("[Block Creator]")
                }
            }

            if (showComments) {
                comments.forEach { comment ->
                    Text(text = "${comment.authorName}: ${comment.text}")
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    TextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    Button(onClick = {
                        viewModel.addComment(clip.id, commentText)
                        commentText = ""
                    }) {
                        Text("Post")
                    }
                }
            }
        }
    }
}
