package com.analogy.clipdeck.sdk.android.youtube

import android.content.Context
import com.analogy.clipdeck.sdk.core.trueskate.AppTabState
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSettings
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSpeed
import com.analogy.clipdeck.sdk.core.youtube.ExportPreferences
import com.analogy.clipdeck.sdk.core.youtube.FeedSortOption
import com.analogy.clipdeck.sdk.core.youtube.YouTubeBlacklist
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilter
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilterEngine
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedSorter
import com.analogy.clipdeck.sdk.core.youtube.YouTubePaginator
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchPage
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

    private val _sort = MutableStateFlow(readSort())
    val sort: StateFlow<FeedSortOption> = _sort.asStateFlow()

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

    private val _visibleCount = MutableStateFlow(PAGE_SIZE)

    private val _nextPageTokens = MutableStateFlow<List<String?>>(
        List(YouTubeTrueSkateQuery.QUERIES.size) { null },
    )

    private val loadMoreMutex = Mutex()

    val visibleClips: StateFlow<List<YouTubeClip>> = combine(
        _clips, _blacklist, _sort, _visibleCount,
    ) { clips, blacklist, sort, visibleCount ->
        val filtered = filteredClips(clips, blacklist, sort)
        YouTubeFeedFilterEngine.apply(filtered, _filter.value).take(visibleCount)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val isAllCaughtUp: StateFlow<Boolean> = combine(
        _nextPageTokens, _visibleCount, _clips, _blacklist,
    ) { tokens, visibleCount, clips, blacklist ->
        val filtered = filteredClips(clips, blacklist, _sort.value)
        !YouTubePaginator.hasMore(tokens) && visibleCount >= filtered.size
    }.stateIn(scope, SharingStarted.Eagerly, false)

    val tabState = AppTabState()

    suspend fun refresh() = withContext(Dispatchers.Default) {
        _isRefreshing.value = true
        try {
            val pages = YouTubeTrueSkateQuery.QUERIES.map { query ->
                async { dataSource.search(query) }
            }.awaitAll()
            _nextPageTokens.value = pages.map { it.nextPageToken }
            val fetched = pages.fold(emptyList<YouTubeClip>()) { accumulated, page ->
                YouTubePaginator.merge(accumulated, page)
            }.filter(YouTubeTrueSkateQuery::isTrueSkate)
            val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
            _clips.value = fetched.map { clip -> clip.copy(isFavorite = clip.videoId in favorites) }
            _visibleCount.value = PAGE_SIZE
        } finally {
            _isRefreshing.value = false
        }
    }

    suspend fun loadMore() = withContext(Dispatchers.Default) {
        if (!loadMoreMutex.tryLock()) return@withContext
        try {
            _isLoadingMore.value = true
            val filtered = filteredClips(_clips.value, _blacklist.value, _sort.value)
            if (_visibleCount.value < filtered.size) {
                _visibleCount.value = (_visibleCount.value + PAGE_SIZE).coerceAtMost(filtered.size)
                return@withContext
            }
            val tokens = _nextPageTokens.value
            val index = tokens.indexOfFirst { !it.isNullOrBlank() }
            if (index < 0) return@withContext
            val token = tokens[index] ?: return@withContext
            val page = dataSource.loadMore(YouTubeTrueSkateQuery.QUERIES[index], token)
            _nextPageTokens.value = YouTubePaginator.advance(tokens, index, page)
            val existing = _clips.value.map { it.videoId }.toSet()
            val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
            val additions = page.clips
                .filter { YouTubeTrueSkateQuery.isTrueSkate(it) && it.videoId !in existing }
                .map { it.copy(isFavorite = it.videoId in favorites) }
            if (additions.isNotEmpty()) {
                _clips.value = YouTubePaginator.merge(
                    _clips.value,
                    YouTubeSearchPage(clips = additions),
                )
            }
            val updatedCount = filteredClips(_clips.value, _blacklist.value, _sort.value).size
            _visibleCount.value = (_visibleCount.value + PAGE_SIZE).coerceAtMost(updatedCount)
        } finally {
            _isLoadingMore.value = false
            loadMoreMutex.unlock()
        }
    }

    fun setSort(value: FeedSortOption) {
        _sort.value = value
        resetPagination()
        preferences.edit().putString(KEY_SORT, value.name).apply()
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

    private fun resetPagination() {
        _visibleCount.value = PAGE_SIZE
        _nextPageTokens.value = List(YouTubeTrueSkateQuery.QUERIES.size) { null }
    }

    private fun filteredClips(
        clips: List<YouTubeClip>,
        blacklist: List<String>,
        sort: FeedSortOption,
    ): List<YouTubeClip> = YouTubeFeedSorter.apply(
        YouTubeBlacklist.filter(clips, blacklist),
        sort,
    )

    private fun readBlacklist(): List<String> {
        val saved = preferences.getStringSet(KEY_BLACKLIST, null)
        return YouTubeBlacklist.normalize(saved?.toList() ?: YouTubeBlacklist.DEFAULT_TAGS)
    }

    private fun readSort(): FeedSortOption = runCatching {
        FeedSortOption.valueOf(preferences.getString(KEY_SORT, FeedSortOption.DEFAULT.name) ?: FeedSortOption.DEFAULT.name)
    }.getOrDefault(FeedSortOption.DEFAULT)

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
        const val PAGE_SIZE = 20
        const val KEY_BLACKLIST = "youtube_blacklist"
        const val KEY_SORT = "feed_sort"
        const val KEY_FAVORITES = "favorite_videos"
        const val KEY_SPEED = "playback_speed"
        const val KEY_LOOP = "playback_loop"
        const val KEY_MUTED = "playback_muted"
        const val KEY_EXPORT_METADATA = "export_metadata"
    }
}
