package com.analogy.trueskatereplays.sdk.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object PlaybackControlBus {
    private val _pauseEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val pauseEvents: SharedFlow<Unit> = _pauseEvents.asSharedFlow()

    fun requestPause() {
        _pauseEvents.tryEmit(Unit)
    }
}

class ScreenOffReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_SCREEN_OFF) {
            PlaybackControlBus.requestPause()
        }
    }
}
