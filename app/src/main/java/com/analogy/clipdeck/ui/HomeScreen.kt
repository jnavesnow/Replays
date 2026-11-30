package com.analogy.clipdeck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.android.youtube.YouTubeThumbnailCache
import com.analogy.clipdeck.sdk.core.youtube.PopularWindow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ClipDeckViewModel,
    thumbnails: YouTubeThumbnailCache,
    favoritesOnly: Boolean = false,
) {
    val clips by (if (favoritesOnly) viewModel.favorites else viewModel.clips)
        .collectAsStateWithLifecycle()
    val window by viewModel.window.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val loadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            if (favoritesOnly) "Favorites" else "True Skate Sandbox",
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            modifier = Modifier.padding(12.dp),
        )

        if (favoritesOnly) {
            Text(
                "Favorite True Skate clips",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
        } else {
            Text(
                "Most popular",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(PopularWindow.entries) { item ->
                    FilterChip(
                        selected = window == item,
                        onClick = { viewModel.setWindow(item) },
                        label = { Text(item.label, maxLines = 1) },
                    )
                }
            }
        }

        if (refreshing && clips.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (clips.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (favoritesOnly) {
                        "No favorite clips yet. Tap the star on a video to add it."
                    } else {
                        "No True Skate clips in this window. Choose another time range."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(clips, key = { _, clip -> clip.videoId + clip.title }) { index, clip ->
                    YouTubeClipCard(
                        clip = clip,
                        thumbnails = thumbnails,
                        onPlay = { viewModel.openPlayer(clip) },
                        onFavorite = { viewModel.toggleFavorite(clip.videoId) },
                    )
                    if (!favoritesOnly && index == clips.size - 1 && clips.size >= 10) {
                        LaunchedEffect(clips.size) { viewModel.loadMore() }
                    }
                }
                if (loadingMore && !favoritesOnly) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                            Text("Loading more clips...")
                        }
                    }
                }
            }
        }
    }
}
