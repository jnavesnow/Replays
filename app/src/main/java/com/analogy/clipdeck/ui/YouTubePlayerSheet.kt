package com.analogy.clipdeck.ui

import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.android.CompliantYouTubePlayer
import com.analogy.clipdeck.sdk.android.YouTubePlayerSnapshot
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackLogic
import com.analogy.clipdeck.sdk.core.youtube.YouTubeComments

@Composable
fun YouTubePlayerScreen(
    viewModel: ClipDeckViewModel,
    thumbnails: com.analogy.clipdeck.sdk.android.youtube.YouTubeThumbnailCache,
) {
    val clip by viewModel.selectedClip.collectAsStateWithLifecycle()
    val settings by viewModel.playback.collectAsStateWithLifecycle()
    val playerError by viewModel.playerError.collectAsStateWithLifecycle()
    val allClips by viewModel.allClips.collectAsStateWithLifecycle()
    val selected = clip ?: return
    val context = LocalContext.current
    val player = remember { CompliantYouTubePlayer(context) }
    var snapshot by remember { mutableStateOf(YouTubePlayerSnapshot()) }

    val recents = remember(allClips, selected.videoId) {
        allClips
            .filter { it.videoId != selected.videoId }
            .sortedByDescending { it.publishedAtMillis ?: Long.MIN_VALUE }
            .take(8)
    }
    val comments = remember(selected.videoId) { YouTubeComments.forClip(selected) }
    val duration = snapshot.durationSeconds.toFloat().coerceAtLeast(1f)

    BackHandler { viewModel.closePlayer() }

    LaunchedEffect(player) {
        player.onSnapshot = { next ->
            Handler(Looper.getMainLooper()).post { snapshot = next }
        }
        player.onError = { message ->
            Handler(Looper.getMainLooper()).post { viewModel.setPlayerError(message) }
        }
    }

    LaunchedEffect(player, selected.videoId) {
        viewModel.clearPlayerError()
        player.load(selected.videoId)
    }

    LaunchedEffect(player, settings.speed, settings.loop, settings.muted) {
        player.setPlaybackRate(settings.speed.value)
        player.setLoop(settings.loop)
        player.setMuted(settings.muted)
    }

    DisposableEffect(player) {
        onDispose {
            player.onSnapshot = null
            player.onError = null
            player.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { viewModel.closePlayer() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        selected.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 2,
                    )
                    Text(
                        "${selected.channel} · ${selected.publishedText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
                IconButton(onClick = { viewModel.toggleFavorite(selected.videoId) }) {
                    Icon(
                        imageVector = if (selected.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (selected.isFavorite) "Remove favorite" else "Add favorite",
                        tint = if (selected.isFavorite) Color(0xFFFFC107) else Color.White,
                    )
                }
                IconButton(onClick = { viewModel.shareClip(context, selected) }) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share",
                        tint = Color.White,
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Column(modifier = Modifier.weight(0.68f).padding(start = 12.dp, end = 6.dp)) {
                    AndroidView(
                        factory = { player.view },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black),
                    )
                    Slider(
                        value = snapshot.currentSeconds.toFloat().coerceIn(0f, duration),
                        onValueChange = { player.seekTo(it.toDouble()) },
                        valueRange = 0f..duration,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "${PlaybackLogic.formatDuration((snapshot.currentSeconds * 1_000L).toLong())} / " +
                            PlaybackLogic.formatDuration((snapshot.durationSeconds * 1_000L).toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { if (snapshot.isPlaying) player.pause() else player.play() }) {
                            Icon(
                                imageVector = if (snapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (snapshot.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = { viewModel.setLoop(!settings.loop) }) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = "Loop",
                                tint = if (settings.loop) MaterialTheme.colorScheme.primary else Color.White,
                            )
                        }
                        IconButton(onClick = { viewModel.setMuted(!settings.muted) }) {
                            Icon(
                                imageVector = if (settings.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (settings.muted) "Unmute" else "Mute",
                                tint = Color.White,
                            )
                        }
                    }
                    Text(
                        "Slow motion",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PlaybackLogic.SPEEDS.forEach { speed ->
                            FilterChip(
                                selected = settings.speed == speed,
                                onClick = { viewModel.setSpeed(speed) },
                                label = { Text(speed.label) },
                            )
                        }
                    }
                    Text(
                        "★ ${selected.ratingText}  ·  ${selected.viewCountText.ifBlank { "views unknown" }}  ·  " +
                            selected.commentCountText.ifBlank { "comments unknown" },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { viewModel.openInYouTube(context) }) {
                            Text("Open in YouTube", color = Color.White, maxLines = 1, softWrap = false)
                        }
                        TextButton(onClick = { viewModel.blockSelectedTag() }) {
                            Text("🚫 Block Tag", color = Color.White, maxLines = 1, softWrap = false)
                        }
                    }
                    if (playerError != null) {
                        Text(
                            "Playback error: $playerError. Use Open in YouTube as fallback.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFF8A80),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.12f)),
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(0.32f)
                        .fillMaxHeight()
                        .padding(start = 6.dp, end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Text(
                            "Most recent uploads",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                        )
                    }
                    items(recents, key = { it.videoId }) { recent ->
                        YouTubeClipCard(
                            clip = recent,
                            thumbnails = thumbnails,
                            compact = true,
                            onPlay = { viewModel.openPlayer(recent) },
                            onFavorite = { viewModel.toggleFavorite(recent.videoId) },
                            onBlockTag = { viewModel.blockTag(it) },
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.12f)),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        "Comments ${selected.commentCountText.ifBlank { "" }}".trim(),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                items(comments, key = { it.id }) { comment ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                comment.author.take(1),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${comment.author} · ${comment.timeAgo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f),
                            )
                            Text(comment.text, style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Text(
                                "${comment.likes} likes",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
        }
    }
}
