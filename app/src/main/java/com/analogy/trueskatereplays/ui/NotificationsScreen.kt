package com.analogy.trueskatereplays.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.trueskatereplays.sdk.android.youtube.YouTubeThumbnailCache

@Composable
fun NotificationsScreen(
    viewModel: TrueSkateReplaysViewModel,
    thumbnails: YouTubeThumbnailCache,
) {
    val clips by viewModel.allClips.collectAsStateWithLifecycle()
    val followed by viewModel.followedChannels.collectAsStateWithLifecycle()
    val now = System.currentTimeMillis()
    val recentWindow = 30L * 24 * 60 * 60 * 1000
    val followedUploads = clips
        .filter { clip -> followed.any { it.equals(clip.channel, ignoreCase = true) } }
        .filter { clip -> (clip.publishedAtMillis ?: 0L) >= now - recentWindow }
        .sortedByDescending { it.publishedAtMillis ?: Long.MIN_VALUE }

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
            if (followed.isEmpty()) {
                item {
                    Text("Follow channels to get upload notifications.", style = MaterialTheme.typography.bodyMedium, color = TrueSkateReplaysBlack.TextSecondary)
                }
            } else if (followedUploads.isEmpty()) {
                item {
                    Text("No recent uploads from followed channels.", style = MaterialTheme.typography.bodyMedium, color = TrueSkateReplaysBlack.TextSecondary)
                }
            } else {
                items(followedUploads, key = { "notif-${it.videoId}" }) { clip ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "${clip.channel} uploaded recently",
                            style = MaterialTheme.typography.labelMedium,
                            color = TrueSkateReplaysBlack.Accent,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        YouTubeClipCard(
                            clip = clip,
                            thumbnails = thumbnails,
                            compact = true,
                            onPlay = { viewModel.openPlayer(clip) },
                            onFavorite = { viewModel.toggleFavorite(clip.videoId) },
                        )
                    }
                }
            }
        }
    }
}
