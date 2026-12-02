package com.analogy.trueskatereplays.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Handler
import android.os.Looper
import android.view.OrientationEventListener
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.trueskatereplays.sdk.android.CompliantYouTubePlayer
import com.analogy.trueskatereplays.sdk.android.YouTubePlayerSnapshot
import com.analogy.trueskatereplays.sdk.core.trueskate.PlaybackLogic

@Composable
internal fun YouTubePlayerSheet(
    viewModel: TrueSkateReplaysViewModel,
    onMessage: (String) -> Unit,
) {
    val selected by viewModel.selectedClip.collectAsStateWithLifecycle()
    val clip = selected ?: return
    val settings by viewModel.playback.collectAsStateWithLifecycle()
    val playerError by viewModel.playerError.collectAsStateWithLifecycle()
    val followedChannels by viewModel.followedChannels.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val player = remember { CompliantYouTubePlayer(context) }
    var snapshot by remember { mutableStateOf(YouTubePlayerSnapshot()) }
    var isFullscreen by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.setSystemBarsVisible(true)
        } else {
            viewModel.closePlayer()
        }
    }

    LaunchedEffect(player) {
        player.onSnapshot = { next ->
            Handler(Looper.getMainLooper()).post { snapshot = next }
        }
        player.onError = { message ->
            Handler(Looper.getMainLooper()).post { viewModel.setPlayerError(message) }
        }
        player.onFullscreenChange = { fullscreen ->
            Handler(Looper.getMainLooper()).post { isFullscreen = fullscreen }
        }
    }

    LaunchedEffect(player, clip.videoId) {
        viewModel.clearPlayerError()
        snapshot = YouTubePlayerSnapshot()
        player.load(clip.videoId)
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
            player.onFullscreenChange = null
            player.release()
        }
    }

    DisposableEffect(activity) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val next = orientation in 60..120 || orientation in 240..300
                if (next != isLandscape) isLandscape = next
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
        onDispose {
            listener.disable()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.setSystemBarsVisible(true)
        }
    }

    val rootModifier = if (isFullscreen) {
        Modifier.fillMaxSize().background(TrueSkateReplaysBlack.Canvas)
    } else {
        Modifier.fillMaxSize().background(TrueSkateReplaysBlack.Canvas).systemBarsPadding()
    }
    val playerPadding = if (isFullscreen && isLandscape) 0.dp else 12.dp
    val controlsPadding = if (isFullscreen) 20.dp else 12.dp
    val duration = snapshot.durationSeconds.toFloat().coerceAtLeast(1f)
    val isFollowing = followedChannels.any { it.equals(clip.channel, ignoreCase = true) }

    Box(modifier = rootModifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isFullscreen) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { viewModel.closePlayer() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TrueSkateReplaysBlack.TextPrimary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            clip.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TrueSkateReplaysBlack.TextPrimary,
                            maxLines = 2,
                        )
                        Text(
                            "${clip.channel} · ${clip.publishedText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TrueSkateReplaysBlack.TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = playerPadding)
                    .then(if (isFullscreen) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f))
                    .background(TrueSkateReplaysBlack.Canvas),
            ) {
                AndroidView(
                    factory = { player.view },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = controlsPadding, vertical = if (isFullscreen) 12.dp else 8.dp),
            ) {
                Slider(
                    value = snapshot.currentSeconds.toFloat().coerceIn(0f, duration),
                    onValueChange = { player.seekTo(it.toDouble()) },
                    valueRange = 0f..duration,
                    modifier = Modifier.fillMaxWidth(),
                )
                val timeLabel = PlaybackLogic.formatDuration((snapshot.currentSeconds * 1_000L).toLong()) +
                    " / " + PlaybackLogic.formatDuration((snapshot.durationSeconds * 1_000L).toLong())
                Text(
                    timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TrueSkateReplaysBlack.TextSecondary,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { if (snapshot.isPlaying) player.pause() else player.play() }) {
                        Icon(
                            imageVector = if (snapshot.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (snapshot.isPlaying) "Pause" else "Play",
                            tint = TrueSkateReplaysBlack.TextPrimary,
                        )
                    }
                    IconButton(onClick = { viewModel.setLoop(!settings.loop) }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = "Loop",
                                tint = if (settings.loop) TrueSkateReplaysBlack.Accent else TrueSkateReplaysBlack.TextPrimary,
                            )
                            if (settings.loop) {
                                Text(
                                    "1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TrueSkateReplaysBlack.Accent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    IconButton(onClick = { viewModel.setMuted(!settings.muted) }) {
                        Icon(
                            imageVector = if (settings.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (settings.muted) "Unmute" else "Mute",
                            tint = TrueSkateReplaysBlack.TextPrimary,
                        )
                    }
                }

                if (!isFullscreen) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = {
                            val speeds = PlaybackLogic.SPEEDS
                            val idx = speeds.indexOf(settings.speed).let { if (it < 0) 0 else it }
                            viewModel.setSpeed(speeds[(idx + 1) % speeds.size])
                        }) {
                            Text("Speed ${settings.speed.label}", color = TrueSkateReplaysBlack.TextPrimary, maxLines = 1)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.toggleFavorite(clip.videoId) }) {
                            Icon(
                                imageVector = if (clip.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (clip.isFavorite) "Remove favorite" else "Add favorite",
                                tint = if (clip.isFavorite) TrueSkateReplaysBlack.Favorite else TrueSkateReplaysBlack.TextPrimary,
                            )
                        }
                        IconButton(onClick = { viewModel.toggleFollowChannel(clip.channel) }) {
                            Icon(
                                imageVector = if (isFollowing) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd,
                                contentDescription = if (isFollowing) "Unfollow" else "Follow",
                                tint = if (isFollowing) TrueSkateReplaysBlack.Accent else TrueSkateReplaysBlack.TextPrimary,
                            )
                        }
                        IconButton(onClick = { viewModel.shareClip(context, clip) }) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share",
                                tint = TrueSkateReplaysBlack.TextPrimary,
                            )
                        }
                    }

                    val meta = buildList {
                        if (clip.viewCountText.isNotBlank()) add(clip.viewCountText)
                        if (clip.likeCountText.isNotBlank()) add(clip.likeCountText)
                        if (clip.commentCountText.isNotBlank()) add(clip.commentCountText)
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = TrueSkateReplaysBlack.TextSecondary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    TextButton(
                        onClick = { viewModel.openInYouTube(context) },
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Text("Open in YouTube", color = TrueSkateReplaysBlack.TextPrimary, maxLines = 1, softWrap = false)
                    }
                }

                if (playerError != null) {
                    Text(
                        "Playback error: $playerError. Use Open in YouTube as fallback.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrueSkateReplaysBlack.Error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
private fun Activity.setSystemBarsVisible(visible: Boolean) {
    val immersiveFlags = View.SYSTEM_UI_FLAG_FULLSCREEN or
        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    window.decorView.systemUiVisibility = if (visible) 0 else immersiveFlags
}
