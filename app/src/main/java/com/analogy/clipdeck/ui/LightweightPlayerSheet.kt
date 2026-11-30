package com.analogy.clipdeck.ui

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackLogic
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSettings
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClip
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LightweightPlayerSheet(viewModel: ClipDeckViewModel) {
    val clip by viewModel.selectedClip.collectAsStateWithLifecycle()
    val settings by viewModel.playback.collectAsStateWithLifecycle()
    val selected = clip ?: return

    ModalBottomSheet(
        onDismissRequest = { viewModel.closePlayer() },
        modifier = Modifier.fillMaxHeight(0.92f),
    ) {
        PlayerContent(selected = selected, settings = settings, viewModel = viewModel)
    }
}

@Composable
private fun PlayerContent(
    selected: TrueSkateClip,
    settings: PlaybackSettings,
    viewModel: ClipDeckViewModel,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember(selected.uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(selected.uri)))
            repeatMode = if (settings.loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            playbackParameters = PlaybackParameters(settings.speed.value)
            volume = if (settings.muted) 0f else 1f
            prepare()
            playWhenReady = true
        }
    }

    var position by remember { mutableStateOf(0L) }
    var isPlaying by remember { mutableStateOf(true) }

    LaunchedEffect(player) {
        while (isActive) {
            position = player.currentPosition
            isPlaying = player.isPlaying
            delay(200L)
        }
    }

    LaunchedEffect(player, settings) {
        player.repeatMode = if (settings.loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        player.playbackParameters = PlaybackParameters(settings.speed.value)
        player.volume = if (settings.muted) 0f else 1f
    }

    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) player.pause()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }

    val durationMs = if (player.duration > 0L) player.duration else selected.durationMs
    val seekEnd = durationMs.toFloat().coerceAtLeast(1f)

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text(selected.displayName, style = MaterialTheme.typography.titleMedium)
        Text("${selected.spotTag} · ${selected.trickTag}", style = MaterialTheme.typography.bodySmall)

        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                }
            },
            update = { view -> view.player = player },
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .padding(vertical = 12.dp),
        )

        Slider(
            value = position.toFloat().coerceIn(0f, seekEnd),
            onValueChange = { player.seekTo(it.toLong()) },
            valueRange = 0f..seekEnd,
        )
        Text("${PlaybackLogic.formatDuration(position)} / ${PlaybackLogic.formatDuration(durationMs)}")

        Row(modifier = Modifier.padding(top = 8.dp)) {
            Button(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                Text(if (isPlaying) "Pause" else "Play")
            }
            Button(onClick = { viewModel.setLoop(!settings.loop) }) {
                Text("Loop: ${if (settings.loop) "On" else "Off"}")
            }
            Button(onClick = { viewModel.setMuted(!settings.muted) }) {
                Text(if (settings.muted) "Unmute" else "Mute")
            }
            Button(onClick = { viewModel.shareClip(context, selected) }) {
                Text("Share Clip")
            }
        }

        Text("Slow motion", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 12.dp))
        Row {
            PlaybackLogic.SPEEDS.forEach { speed ->
                FilterChip(
                    selected = settings.speed == speed,
                    onClick = { viewModel.setSpeed(speed) },
                    label = { Text(speed.label) },
                )
            }
        }
    }
}
