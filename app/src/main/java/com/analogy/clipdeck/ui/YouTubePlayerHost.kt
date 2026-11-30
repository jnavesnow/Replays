package com.analogy.clipdeck.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.analogy.clipdeck.sdk.android.CompliantYouTubePlayer
import com.analogy.clipdeck.sdk.android.PlaybackControlBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun YouTubePlayerHost(videoId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember { CompliantYouTubePlayer(context) }

    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        lifecycle.addObserver(observer)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = player.pause()
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        val job = CoroutineScope(Dispatchers.Main.immediate).launch {
            PlaybackControlBus.pauseEvents.collect { player.pause() }
        }
        onDispose {
            lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
            job.cancel()
            player.release()
        }
    }

    AndroidView(
        factory = { player.view },
        modifier = modifier,
        update = { player.load(videoId) },
    )
}
