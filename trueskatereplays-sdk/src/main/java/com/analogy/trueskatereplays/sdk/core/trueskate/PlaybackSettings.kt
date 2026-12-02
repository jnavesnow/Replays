package com.analogy.trueskatereplays.sdk.core.trueskate

enum class PlaybackSpeed(val label: String, val value: Float) {
    QUARTER("0.25x", 0.25f),
    HALF("0.5x", 0.5f),
    NORMAL("1.0x", 1f),
}

data class PlaybackSettings(
    val speed: PlaybackSpeed = PlaybackSpeed.NORMAL,
    val loop: Boolean = true,
    val muted: Boolean = false,
) {
    fun copySpeed(speed: PlaybackSpeed) = copy(speed = speed)
}

data class PlaybackUiState(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val settings: PlaybackSettings = PlaybackSettings(),
) {
    fun togglePlay() = copy(isPlaying = !isPlaying)
}

object PlaybackLogic {
    val SPEEDS = listOf(PlaybackSpeed.QUARTER, PlaybackSpeed.HALF, PlaybackSpeed.NORMAL)

    fun nextSpeed(current: PlaybackSpeed): PlaybackSpeed {
        val index = SPEEDS.indexOf(current)
        return SPEEDS[(index + 1) % SPEEDS.size]
    }

    fun repeatMode(loop: Boolean): Int = if (loop) 2 else 0

    fun volume(muted: Boolean): Float = if (muted) 0f else 1f

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1_000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "$minutes:${seconds.toString().padStart(2, '0')}"
    }

    fun progressPercent(positionMs: Long, durationMs: Long): Float =
        if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}
