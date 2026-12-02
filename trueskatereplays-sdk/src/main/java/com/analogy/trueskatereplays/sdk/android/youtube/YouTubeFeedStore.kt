package com.analogy.trueskatereplays.sdk.android.youtube

import android.content.Context
import android.util.Log
import com.analogy.trueskatereplays.sdk.core.trueskate.AppTabState
import com.analogy.trueskatereplays.sdk.core.trueskate.PlaybackSettings
import com.analogy.trueskatereplays.sdk.core.trueskate.PlaybackSpeed
import com.analogy.trueskatereplays.sdk.core.youtube.ExportPreferences
import com.analogy.trueskatereplays.sdk.core.youtube.FeedSortOption
import com.analogy.trueskatereplays.sdk.core.youtube.TrueSkateBlacklistGate
import com.analogy.trueskatereplays.sdk.core.youtube.TrueSkateGate
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeBlacklist
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeClip
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeDropCounts
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeFeedAudit
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeFeedSorter
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeFetchAudit
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubePaginator
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchPage
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeTrueSkateQuery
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

class YouTubeFeedStore(
    context: Context,
    private val dataSource: YouTubeSearchDataSource,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val preferences = context.applicationContext
        .getSharedPreferences("trueskatereplays_youtube", Context.MODE_PRIVATE)

    private val _clips = MutableStateFlow(emptyList<YouTubeClip>())
    val allClips: StateFlow<List<YouTubeClip>> = _clips.asStateFlow()

    private val _followedChannels = MutableStateFlow(readFollowedChannels())
    val followedChannels: StateFlow<Set<String>> = _followedChannels.asStateFlow()

    private val _blacklist = MutableStateFlow(readBlacklist())
    val blacklist: StateFlow<List<String>> = _blacklist.asStateFlow()

    private val _sort = MutableStateFlow(readSort())
    val sort: StateFlow<FeedSortOption> = _sort.asStateFlow()

    private val _playback = MutableStateFlow(readPlayback())
    val playback: StateFlow<PlaybackSettings> = _playback.asStateFlow()

    private val _export = MutableStateFlow(readExport())
    val export: StateFlow<ExportPreferences> = _export.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _audit = MutableStateFlow(YouTubeFeedAudit())
    val audit: StateFlow<YouTubeFeedAudit> = _audit.asStateFlow()

    private val _visibleCount = MutableStateFlow(MIN_VISIBLE_CLIPS)

    private val _nextPageTokens = MutableStateFlow<List<String?>>(
        List(YouTubeTrueSkateQuery.QUERIES.size) { null },
    )

    private val loadMoreMutex = Mutex()

    private val filteredQueue: StateFlow<List<YouTubeClip>> = combine(
        _clips,
        _blacklist,
        _sort,
    ) { clips, blacklist, sort -> filteredClips(clips, blacklist, sort) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val visibleClips: StateFlow<List<YouTubeClip>> = combine(
        filteredQueue,
        _visibleCount,
    ) { queue, visibleCount -> queue.take(visibleCount) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val isAllCaughtUp: StateFlow<Boolean> = combine(
        _nextPageTokens,
        _visibleCount,
        filteredQueue,
    ) { tokens, visibleCount, queue ->
        !YouTubePaginator.hasMore(tokens) && visibleCount >= queue.size
    }.stateIn(scope, SharingStarted.Eagerly, false)

    val tabState = AppTabState()

    suspend fun refresh() = withContext(Dispatchers.Default) {
        _isRefreshing.value = true
        var audit = YouTubeFeedAudit(operation = "refresh", fetcherMode = "searching")
        publishAudit(audit)
        try {
            val pages = YouTubeTrueSkateQuery.QUERIES.map { query -> dataSource.search(query) }

            pages.forEach { audit = accumulateFetch(audit, it.audit, initial = true) }
            val fetched = pages.flatMap { it.clips }
            audit = accumulateStore(audit, classify(fetched, emptySet()))

            _nextPageTokens.value = pages.map { it.nextPageToken }
            val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
            _clips.value = YouTubePaginator.mergeByVideoId(emptyList(), fetched)
                .filter { TrueSkateGate.accepts(it, _blacklist.value) }
                .map { clip -> clip.copy(isFavorite = clip.videoId in favorites) }
            _visibleCount.value = MIN_VISIBLE_CLIPS.coerceAtMost(filteredQueueSnapshot().size)

            audit = backfillToTarget(audit, MIN_VISIBLE_CLIPS)
            publishAudit(audit)
        } catch (error: Exception) {
            publishAudit(audit.withError(error))
        } finally {
            _isRefreshing.value = false
        }
    }

    suspend fun loadMore() = withContext(Dispatchers.Default) {
        if (!loadMoreMutex.tryLock()) return@withContext
        try {
            _isLoadingMore.value = true
            var audit = YouTubeFeedAudit(operation = "loadMore", fetcherMode = "paging")
            publishAudit(audit)
            val target = maxOf(MIN_VISIBLE_CLIPS, _visibleCount.value + PAGE_SIZE)
            audit = backfillToTarget(audit, target)
            _visibleCount.value = target.coerceAtMost(filteredQueueSnapshot().size)
            publishAudit(audit)
        } finally {
            _isLoadingMore.value = false
            loadMoreMutex.unlock()
        }
    }

    fun setSort(value: FeedSortOption) {
        _sort.value = value
        resetPagination()
        preferences.edit().putString(KEY_SORT, value.name).apply()
        publishAudit(_audit.value.copy(operation = "sort"))
    }

    fun addBlacklistTag(tag: String) {
        val next = YouTubeBlacklist.normalize(_blacklist.value + tag)
        persistBlacklist(next)
        _visibleCount.value = MIN_VISIBLE_CLIPS.coerceAtMost(filteredQueueSnapshot().size)
        publishAudit(_audit.value.copy(operation = "blacklist"))
    }

    fun blockTag(tag: String) = addBlacklistTag(tag)

    fun removeBlacklistTag(tag: String) {
        val next = _blacklist.value.filterNot { it.equals(tag, ignoreCase = true) }
        persistBlacklist(next)
        _visibleCount.value = MIN_VISIBLE_CLIPS.coerceAtMost(filteredQueueSnapshot().size)
        publishAudit(_audit.value.copy(operation = "blacklist"))
    }

    fun resetBlacklist() {
        persistBlacklist(YouTubeBlacklist.DEFAULT_TAGS)
        _visibleCount.value = MIN_VISIBLE_CLIPS.coerceAtMost(filteredQueueSnapshot().size)
        publishAudit(_audit.value.copy(operation = "blacklist"))
    }

    fun toggleFavorite(videoId: String) {
        val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toMutableSet()
        if (!favorites.add(videoId)) favorites.remove(videoId)
        preferences.edit().putStringSet(KEY_FAVORITES, favorites).apply()
        _clips.value = _clips.value.map {
            if (it.videoId == videoId) it.copy(isFavorite = videoId in favorites) else it
        }
    }

    fun toggleFollowChannel(channel: String) {
        val normalized = channel.trim()
        if (normalized.isBlank()) return
        val channels = _followedChannels.value.toMutableSet()
        val existing = channels.firstOrNull { it.equals(normalized, ignoreCase = true) }
        if (existing != null) channels.remove(existing) else channels.add(normalized)
        preferences.edit().putStringSet(KEY_FOLLOWED_CHANNELS, channels).apply()
        _followedChannels.value = channels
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

    private fun persistBlacklist(tags: List<String>) {
        _blacklist.value = writeBlacklist(tags)
    }

    private fun writeBlacklist(tags: List<String>): List<String> {
        val next = YouTubeBlacklist.normalize(tags)
        preferences.edit()
            .putStringSet(KEY_BLACKLIST, next.toSet())
            .putInt(KEY_BLACKLIST_VERSION, BLACKLIST_VERSION)
            .apply()
        return next
    }

    private fun resetPagination() {
        _visibleCount.value = MIN_VISIBLE_CLIPS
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

    private fun filteredQueueSnapshot(): List<YouTubeClip> = filteredClips(
        _clips.value,
        _blacklist.value,
        _sort.value,
    )

    private fun hasLiveToken(): Boolean = _nextPageTokens.value.any { !it.isNullOrBlank() }

    private suspend fun backfillToTarget(
        base: YouTubeFeedAudit,
        targetVisible: Int,
    ): YouTubeFeedAudit {
        var audit = base
        var guard = 0
        while (
            audit.pagesFetched < MAX_BACKFILL_PAGES &&
            filteredQueueSnapshot().size < targetVisible &&
            hasLiveToken() &&
            guard < MAX_BACKFILL_PAGES * 2
        ) {
            audit = fetchOneContinuationPage(audit)
            guard++
        }
        return audit
    }

    private suspend fun fetchOneContinuationPage(base: YouTubeFeedAudit): YouTubeFeedAudit {
        var audit = base
        val tokens = _nextPageTokens.value
        val index = tokens.indexOfFirst { !it.isNullOrBlank() }
        if (index < 0) return audit.withMessage("no continuation tokens available")
        val token = tokens[index] ?: return audit.withMessage("continuation token was null")
        val query = YouTubeTrueSkateQuery.QUERIES.getOrNull(index)
            ?: return audit.withMessage("no query for continuation token")

        val page = try {
            dataSource.loadMore(query, token)
        } catch (error: Exception) {
            YouTubeSearchPage(
                audit = YouTubeFetchAudit(
                    mode = "primary",
                    query = query,
                    operation = "loadMore",
                    error = error.message ?: error::class.java.simpleName,
                ),
            )
        }

        audit = accumulateFetch(audit, page.audit.copy(query = query, operation = "loadMore"))
        val existingIds = _clips.value.map { it.videoId }.toSet()
        audit = accumulateStore(audit, classify(page.clips, existingIds))
        _nextPageTokens.value = YouTubePaginator.advance(tokens, index, page)

        val favorites = preferences.getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
        val additions = page.clips
            .filter { TrueSkateGate.accepts(it, _blacklist.value) && it.videoId !in existingIds }
            .map { it.copy(isFavorite = it.videoId in favorites) }
        if (additions.isNotEmpty()) {
            _clips.value = YouTubePaginator.mergeByVideoId(_clips.value, additions)
        }

        publishAudit(audit)
        return audit
    }

    private data class StoreDropDelta(
        val nonTrueSkate: Int,
        val falsePositive: Int,
        val duplicate: Int,
        val blacklist: Int,
        val sortWindow: Int,
        val trueSkateKept: Int,
    )

    private fun classify(
        incoming: List<YouTubeClip>,
        existingIds: Set<String>,
    ): StoreDropDelta {
        val notAlreadyStored = incoming.filter { it.videoId !in existingIds }
        val duplicateExisting = incoming.size - notAlreadyStored.size
        val unique = YouTubePaginator.mergeByVideoId(emptyList(), notAlreadyStored)
        val duplicateIncoming = notAlreadyStored.size - unique.size
        val positive = unique.filter { TrueSkateGate.containsPositive(TrueSkateGate.metadata(it)) }
        val nonTrueSkate = unique.size - positive.size
        val futureUploads = positive.filter { TrueSkateGate.isFutureUpload(it) }
        val falsePositives = positive.filterNot { it in futureUploads }.filter {
            TrueSkateBlacklistGate.rejects(TrueSkateGate.metadata(it), emptyList())
        }
        val userRejected = positive.filterNot {
            it in futureUploads || it in falsePositives
        }.filter {
            TrueSkateBlacklistGate.rejects(TrueSkateGate.metadata(it), _blacklist.value)
        }
        val kept = positive.filterNot {
            it in futureUploads || it in falsePositives || it in userRejected
        }
        val afterSort = YouTubeFeedSorter.apply(kept, _sort.value)
        return StoreDropDelta(
            nonTrueSkate = nonTrueSkate,
            falsePositive = falsePositives.size + futureUploads.size,
            duplicate = duplicateExisting + duplicateIncoming,
            blacklist = userRejected.size,
            sortWindow = kept.size - afterSort.size,
            trueSkateKept = kept.size,
        )
    }

    private fun accumulateFetch(
        audit: YouTubeFeedAudit,
        fetch: YouTubeFetchAudit,
        initial: Boolean = false,
    ): YouTubeFeedAudit = audit.copy(
        fetcherMode = when (audit.fetcherMode) {
            "idle", "searching", "paging" -> fetch.mode
            else -> audit.fetcherMode
        },
        lastQuery = fetch.query.ifBlank { audit.lastQuery },
        initialPages = audit.initialPages + if (initial) 1 else 0,
        pagesFetched = audit.pagesFetched + if (initial) 0 else 1,
        rawRendererCount = audit.rawRendererCount + fetch.rawRendererCount,
        parsedCount = audit.parsedCount + fetch.parsedCount,
        errors = if (fetch.error.isNullOrBlank()) audit.errors else (audit.errors + fetch.error).distinct(),
    )

    private fun accumulateStore(
        audit: YouTubeFeedAudit,
        delta: StoreDropDelta,
    ): YouTubeFeedAudit = audit.copy(
        trueSkateKept = audit.trueSkateKept + delta.trueSkateKept,
        drops = YouTubeDropCounts(
            nonTrueSkate = audit.drops.nonTrueSkate + delta.nonTrueSkate,
            falsePositive = audit.drops.falsePositive + delta.falsePositive,
            duplicate = audit.drops.duplicate + delta.duplicate,
            blacklist = audit.drops.blacklist + delta.blacklist,
            sortWindow = audit.drops.sortWindow + delta.sortWindow,
        ),
    )

    private fun publishAudit(base: YouTubeFeedAudit) {
        val queue = filteredQueueSnapshot()
        val tokens = _nextPageTokens.value
        val next = base.copy(
            visiblePostFilter = queue.take(_visibleCount.value).size,
            queuedPostFilter = queue.size,
            visibleCap = _visibleCount.value,
            tokensLive = tokens.count { !it.isNullOrBlank() },
            tokensTotal = tokens.size,
            tokenStates = tokens.mapIndexed { index, token ->
                "q$index=${if (token.isNullOrBlank()) "none" else token.take(8) + "…"}"
            },
        )
        _audit.value = next
        Log.i(TAG, next.summary())
        Log.d(TAG, next.details())
    }

    private fun YouTubeFeedAudit.withError(error: Exception): YouTubeFeedAudit =
        withMessage(error.message ?: error::class.java.simpleName)

    private fun YouTubeFeedAudit.withMessage(message: String): YouTubeFeedAudit =
        copy(errors = if (message.isBlank()) errors else errors + message)

    private fun readBlacklist(): List<String> {
        val version = preferences.getInt(KEY_BLACKLIST_VERSION, 0)
        if (version != BLACKLIST_VERSION) {
            return writeBlacklist(YouTubeBlacklist.DEFAULT_TAGS)
        }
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

    private fun readFollowedChannels(): Set<String> =
        preferences.getStringSet(KEY_FOLLOWED_CHANNELS, emptySet()).orEmpty()
            .map { it.trim() }.filter { it.isNotBlank() }.toSet()

    private companion object {
        const val PAGE_SIZE = 20
        const val MIN_VISIBLE_CLIPS = 20
        const val MAX_BACKFILL_PAGES = 4
        const val TAG = "True Skate ReplaysFeedAudit"
        const val KEY_BLACKLIST = "youtube_blacklist"
        const val KEY_BLACKLIST_VERSION = "youtube_blacklist_version"
        const val BLACKLIST_VERSION = 2
        const val KEY_SORT = "feed_sort"
        const val KEY_FAVORITES = "favorite_videos"
        const val KEY_SPEED = "playback_speed"
        const val KEY_LOOP = "playback_loop"
        const val KEY_MUTED = "playback_muted"
        const val KEY_EXPORT_METADATA = "export_metadata"
        const val KEY_FOLLOWED_CHANNELS = "followed_channels"
    }
}
