package com.analogy.clipdeck.sdk.android.youtube

import android.content.Context
import com.analogy.clipdeck.sdk.core.trueskate.AppTabState
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSettings
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSpeed
import com.analogy.clipdeck.sdk.core.youtube.ExportPreferences
import com.analogy.clipdeck.sdk.core.youtube.PopularWindow
import com.analogy.clipdeck.sdk.core.youtube.YouTubeBlacklist
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilter
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilterEngine
import com.analogy.clipdeck.sdk.core.youtube.YouTubePopularFilter
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.clipdeck.sdk.core.youtube.YouTubeTrueSkateQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

class YouTubeFeedStore(
    context: Context,
    private val dataSource: YouTubeSearchDataSource,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val preferences = context.applicationContext
        .getSharedPreferences("clipdeck_youtube", Context.MODE_PRIVATE)

    private val _clips = MutableStateFlow(emptyList<YouTubeClip>())
    val allClips: StateFlow<List<YouTubeClip>> = _clips.asStateFlow()

    private val _blacklist = MutableStateFlow(readBlacklist())
    val blacklist: StateFlow<List<String>> = _blacklist.asStateFlow()

    private val _window = MutableStateFlow(readWindow())
    val window: StateFlow<PopularWindow> = _window.asStateFlow()

    private val _filter = MutableStateFlow(YouTubeFeedFilter.ALL)
    val filter: StateFlow<YouTubeFeedFilter> = _filter.asStateFlow()

    private val _playback = MutableStateFlow(readPlayback())
    val playback: StateFlow<PlaybackSettings> = _playback.asStateFlow()

    private val _export = MutableStateFlow(readExport())
    val export: StateFlow<ExportPreferences> = _export.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _loadedCount = MutableStateFlow(PAGE_SIZE * 2)

    private val _continuationTokens = MutableStateFlow<List<String?>>(
        List(YouTubeTrueSkateQuery.QUERIES.size) { null },
    )

    private val loadMoreMutex = Mutex()

    val visibleClips: StateFlow<List<YouTubeClip>> = combine(
        _clips, _blacklist, _window, _filter, _loadedCount,
    ) { clips, blacklist, window, filter, loadedCount ->
        val clean = YouTubeBlacklist.filter(clips, blacklist)
        val popular = YouTubePopularFilter.apply(clean, window)
        YouTubeFeedFilterEngine.apply(popular, filter).take(loadedCount)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val tabState = AppTabState()

    suspend fun refresh() = withContext(Dispatchers.Default) {
        _isRefreshing.value = true
        try {
            val pages = YouTubeTrueSkateQuery.QUERIES.map { query ->
                async { dataSource.search(query) }
            }.awaitAll()
            _continuationTokens.value = pages.map { it.continuation }
            val fetched = pages.flatMap { it.clips }
                .filter(YouTubeTrueSkateQuery::isTrueSkate)
                .distinctBy { it.videoId }
            val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
            _clips.value = fetched.map { clip -> clip.copy(isFavorite = clip.videoId in favorites) }
            _loadedCount.value = PAGE_SIZE * 2
        } finally {
            _isRefreshing.value = false
        }
    }

    suspend fun loadMore() = withContext(Dispatchers.Default) {
        if (!loadMoreMutex.tryLock()) return@withContext
        try {
            _isLoadingMore.value = true
            val tokens = _continuationTokens.value
            val index = tokens.indexOfFirst { !it.isNullOrBlank() }
            if (index < 0) {
                _loadedCount.value += PAGE_SIZE
                return@withContext
            }
            val token = tokens[index] ?: return@withContext
            val page = dataSource.loadMore(YouTubeTrueSkateQuery.QUERIES[index], token)
            _continuationTokens.value = tokens.toMutableList().also { it[index] = page.continuation }
            val existing = _clips.value.map { it.videoId }.toSet()
            val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
            val additions = page.clips
                .filter { YouTubeTrueSkateQuery.isTrueSkate(it) && it.videoId !in existing }
                .map { it.copy(isFavorite = it.videoId in favorites) }
            if (additions.isNotEmpty()) _clips.value = _clips.value + additions
            _loadedCount.value += PAGE_SIZE
        } finally {
            _isLoadingMore.value = false
            loadMoreMutex.unlock()
        }
    }

    fun setWindow(value: PopularWindow) {
        _window.value = value
        preferences.edit().putString(KEY_WINDOW, value.name).apply()
    }

    fun setFilter(value: YouTubeFeedFilter) {
        _filter.value = value
    }

    fun addBlacklistTag(tag: String) {
        val next = YouTubeBlacklist.normalize(_blacklist.value + tag)
        _blacklist.value = next
        preferences.edit().putStringSet(KEY_BLACKLIST, next.toSet()).apply()
    }

    fun removeBlacklistTag(tag: String) {
        val next = _blacklist.value.filterNot { it.equals(tag, ignoreCase = true) }
        _blacklist.value = next
        preferences.edit().putStringSet(KEY_BLACKLIST, next.toSet()).apply()
    }

    fun resetBlacklist() {
        val next = YouTubeBlacklist.DEFAULT_TAGS
        _blacklist.value = next
        preferences.edit().putStringSet(KEY_BLACKLIST, next.toSet()).apply()
    }

    fun toggleFavorite(videoId: String) {
        val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toMutableSet()
        if (!favorites.add(videoId)) favorites.remove(videoId)
        preferences.edit().putStringSet(KEY_FAVORITES, favorites).apply()
        _clips.value = _clips.value.map {
            if (it.videoId == videoId) it.copy(isFavorite = videoId in favorites) else it
        }
    }

    fun setSpeed(value: PlaybackSpeed) {
        _playback.value = _playback.value.copy(speed = value)
        preferences.edit().putString(KEY_SPEED, value.name).apply()
    }

    fun setLoop(value: Boolean) {
        _playback.value = _playback.value.copy(loop = value)
        preferences.edit().putBoolean(KEY_LOOP, value).apply()
    }

    fun setMuted(value: Boolean) {
        _playback.value = _playback.value.copy(muted = value)
        preferences.edit().putBoolean(KEY_MUTED, value).apply()
    }

    fun setExportPreferences(value: ExportPreferences) {
        _export.value = value
        preferences.edit().putBoolean(KEY_EXPORT_METADATA, value.includeMetadata).apply()
    }

    fun close() {
        scope.cancel()
    }

    private fun readBlacklist(): List<String> {
        val saved = preferences.getStringSet(KEY_BLACKLIST, null)
        return YouTubeBlacklist.normalize(saved?.toList() ?: YouTubeBlacklist.DEFAULT_TAGS)
    }

    private fun readWindow(): PopularWindow = runCatching {
        PopularWindow.valueOf(preferences.getString(KEY_WINDOW, PopularWindow.ALLTIME.name) ?: "ALLTIME")
    }.getOrDefault(PopularWindow.ALLTIME)

    private fun readPlayback(): PlaybackSettings {
        val speed = runCatching {
            PlaybackSpeed.valueOf(preferences.getString(KEY_SPEED, PlaybackSpeed.NORMAL.name) ?: "NORMAL")
        }.getOrDefault(PlaybackSpeed.NORMAL)
        return PlaybackSettings(
            speed = speed,
            loop = preferences.getBoolean(KEY_LOOP, true),
            muted = preferences.getBoolean(KEY_MUTED, false),
        )
    }

    private fun readExport(): ExportPreferences = ExportPreferences(
        includeMetadata = preferences.getBoolean(KEY_EXPORT_METADATA, true),
    )

    private companion object {
        const val PAGE_SIZE = 5
        const val KEY_BLACKLIST = "youtube_blacklist"
        const val KEY_WINDOW = "popular_window"
        const val KEY_FAVORITES = "favorite_videos"
        const val KEY_SPEED = "playback_speed"
        const val KEY_LOOP = "playback_loop"
        const val KEY_MUTED = "playback_muted"
        const val KEY_EXPORT_METADATA = "export_metadata"
    }
}
