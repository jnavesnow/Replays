package com.analogy.clipdeck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.android.youtube.YouTubeThumbnailCache

private data class NotificationItem(val title: String, val body: String, val time: String)

@Composable
fun NotificationsScreen(
    viewModel: ClipDeckViewModel,
    thumbnails: YouTubeThumbnailCache,
) {
    val clips by viewModel.allClips.collectAsStateWithLifecycle()
    val latest = clips.maxByOrNull { it.publishedAtMillis ?: Long.MIN_VALUE }
    val alerts = listOf(
        NotificationItem("Clip alert", "New True Skate upload matched your feed filters.", "now"),
        NotificationItem("Reply", "SkateBro replied in Messages about your line.", "18m"),
        NotificationItem("Feed update", "Tag blacklist and time filters were applied to new pages.", "1h"),
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            "Notifications",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(12.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(alerts.size) { index ->
                val alert = alerts[index]
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(alert.title, style = MaterialTheme.typography.titleMedium)
                        Text(alert.body, style = MaterialTheme.typography.bodySmall)
                        Text(alert.time, style = MaterialTheme.typography.labelSmall)
                        if (index == 0 && latest != null) {
                            YouTubeClipCard(
                                clip = latest,
                                thumbnails = thumbnails,
                                compact = true,
                                onPlay = { viewModel.openPlayer(latest) },
                                onFavorite = { viewModel.toggleFavorite(latest.videoId) },
                            )
                        }
                    }
                }
            }
        }
    }
}
