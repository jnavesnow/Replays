package com.analogy.clipdeck.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.analogy.clipdeck.sdk.android.youtube.YouTubeThumbnailCache
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeTagExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun YouTubeClipCard(
    clip: YouTubeClip,
    thumbnails: YouTubeThumbnailCache,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onBlockTag: (String) -> Unit = {},
    compact: Boolean = false,
) {
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, clip.videoId) {
        value = withContext(Dispatchers.IO) { thumbnails.get(clip) }
    }
    val tags = YouTubeTagExtractor.displayTags(clip)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 132.dp else 188.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                bitmap?.let { frame ->
                    Image(
                        bitmap = frame.asImageBitmap(),
                        contentDescription = "Thumbnail for ${clip.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.45f)),
                ) {
                    Text(
                        "▶",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                if (clip.durationText.isNotBlank()) {
                    Text(
                        clip.durationText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd)) {
                    Text(if (clip.isFavorite) "★" else "☆", color = Color.White)
                }
            }
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    clip.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${clip.channel}  ·  ${clip.publishedText.ifBlank { "date unknown" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (clip.matchedTrueSkateTags.isNotEmpty()) {
                    Text(
                        "True Skate tags: ${clip.matchedTrueSkateTags.take(4).joinToString(" · ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!compact && tags.isNotEmpty()) {
                    tags.take(8).forEach { tag ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onBlockTag(tag) }) {
                                Text("🚫 Block Tag", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
                Text(
                    "★ ${clip.ratingText}  ·  ${clip.viewCountText.ifBlank { "views unknown" }}  ·  " +
                        clip.commentCountText.ifBlank { "comments unknown" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
