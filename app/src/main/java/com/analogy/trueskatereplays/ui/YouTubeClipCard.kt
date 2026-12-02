package com.analogy.trueskatereplays.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.analogy.trueskatereplays.sdk.android.youtube.YouTubeThumbnailCache
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun YouTubeClipCard(
    clip: YouTubeClip,
    thumbnails: YouTubeThumbnailCache,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    compact: Boolean = false,
) {
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, clip.videoId) {
        value = withContext(Dispatchers.IO) { thumbnails.get(clip) }
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        colors = CardDefaults.cardColors(
            containerColor = TrueSkateReplaysBlack.Surface,
            contentColor = TrueSkateReplaysBlack.TextPrimary,
        ),
        border = BorderStroke(1.dp, TrueSkateReplaysBlack.Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 132.dp else 188.dp)
                    .background(TrueSkateReplaysBlack.SurfaceElevated),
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
                        .background(TrueSkateReplaysBlack.Canvas.copy(alpha = 0.45f)),
                ) {
                    Text(
                        "▶",
                        color = TrueSkateReplaysBlack.TextPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                if (clip.durationText.isNotBlank()) {
                    Text(
                        clip.durationText,
                        color = TrueSkateReplaysBlack.TextPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(TrueSkateReplaysBlack.Canvas.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd)) {
                    Text(if (clip.isFavorite) "★" else "☆", color = TrueSkateReplaysBlack.TextPrimary)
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
                    color = TrueSkateReplaysBlack.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                val meta = buildList {
                    if (clip.viewCountText.isNotBlank()) add(clip.viewCountText)
                    if (clip.likeCountText.isNotBlank()) add(clip.likeCountText)
                    if (clip.commentCountText.isNotBlank()) add(clip.commentCountText)
                }.joinToString("  ·  ")
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = TrueSkateReplaysBlack.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}
