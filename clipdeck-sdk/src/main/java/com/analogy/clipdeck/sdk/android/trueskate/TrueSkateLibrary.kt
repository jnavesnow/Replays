package com.analogy.clipdeck.sdk.android.trueskate

import android.content.Context
import com.analogy.clipdeck.sdk.core.trueskate.AppTabState
import com.analogy.clipdeck.sdk.core.trueskate.ClipFilter
import com.analogy.clipdeck.sdk.core.trueskate.ExportPreferences
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSettings
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSpeed
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClip
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClipFilter
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class TrueSkateLibrary(
    private val context: Context,
    private val scanner: TrueSkateMediaScanner,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val preferences = context.getSharedPreferences("clipdeck_trueskate", Context.MODE_PRIVATE)
    private val _clips = MutableStateFlow(emptyList<TrueSkateClip>())
    val clips: StateFlow<List<TrueSkateClip>> = _clips.asStateFlow()

    private val _filter = MutableStateFlow(ClipFilter.ALL)
    val filter: StateFlow<ClipFilter> = _filter.asStateFlow()

    private val _playback = MutableStateFlow(readPlaybackSettings())
    val playback: StateFlow<PlaybackSettings> = _playback.asStateFlow()

    private val _export = MutableStateFlow(readExportPreferences())
    val export: StateFlow<ExportPreferences> = _export.asStateFlow()

    private val _permissionGranted = MutableStateFlow(false)
    val permissionGranted: StateFlow<Boolean> = _permissionGranted.asStateFlow()

    val visibleClips: StateFlow<List<TrueSkateClip>> = combine(_clips, _filter) { all, selected ->
        TrueSkateClipFilter.apply(TrueSkateClipFilter.onlyTrueSkate(all), selected)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val tabState = AppTabState()

    fun close() {
        scope.cancel()
    }

    fun refresh() {
        val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
        val scanned = TrueSkateClipFilter.onlyTrueSkate(scanner.scan())
        _clips.value = scanned.map { clip -> clip.copy(isFavorite = clip.id in favorites) }
    }

    fun setPermissionGranted(granted: Boolean) {
        _permissionGranted.value = granted
    }

    fun setFilter(filter: ClipFilter) {
        _filter.value = filter
    }

    fun toggleFavorite(clipId: String) {
        val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toMutableSet()
        if (!favorites.add(clipId)) favorites.remove(clipId)
        preferences.edit().putStringSet(KEY_FAVORITES, favorites).apply()
        _clips.value = _clips.value.map { if (it.id == clipId) it.copy(isFavorite = !it.isFavorite) else it }
    }

    fun setSpeed(speed: PlaybackSpeed) {
        _playback.value = _playback.value.copySpeed(speed)
        preferences.edit().putString(KEY_SPEED, speed.name).apply()
    }

    fun setLoop(loop: Boolean) {
        _playback.value = _playback.value.copy(loop = loop)
        preferences.edit().putBoolean(KEY_LOOP, loop).apply()
    }

    fun setMuted(muted: Boolean) {
        _playback.value = _playback.value.copy(muted = muted)
        preferences.edit().putBoolean(KEY_MUTED, muted).apply()
    }

    fun setExportPreferences(value: ExportPreferences) {
        _export.value = value
        preferences.edit()
            .putBoolean(KEY_EXPORT_METADATA, value.includeMetadata)
            .putString(KEY_EXPORT_FORMAT, value.format)
            .apply()
    }

    fun isTrueSkatePackageInstalled(): Boolean = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(TrueSkateCatalog.PACKAGE_NAME, 0) != null
    } catch (error: Exception) {
        false
    }

    private fun readPlaybackSettings(): PlaybackSettings {
        val speed = runCatching { PlaybackSpeed.valueOf(preferences.getString(KEY_SPEED, PlaybackSpeed.NORMAL.name) ?: "NORMAL") }
            .getOrDefault(PlaybackSpeed.NORMAL)
        return PlaybackSettings(
            speed = speed,
            loop = preferences.getBoolean(KEY_LOOP, true),
            muted = preferences.getBoolean(KEY_MUTED, false),
        )
    }

    private fun readExportPreferences(): ExportPreferences = ExportPreferences(
        includeMetadata = preferences.getBoolean(KEY_EXPORT_METADATA, true),
        format = preferences.getString(KEY_EXPORT_FORMAT, "MP4") ?: "MP4",
    )

    private companion object {
        const val KEY_FAVORITES = "favorites"
        const val KEY_SPEED = "playback_speed"
        const val KEY_LOOP = "playback_loop"
        const val KEY_MUTED = "playback_muted"
        const val KEY_EXPORT_METADATA = "export_metadata"
        const val KEY_EXPORT_FORMAT = "export_format"
    }
}
