package com.analogy.trueskatereplays.sdk.core.youtube

import java.util.Locale

data class YouTubeClip(
    val videoId: String,
    val title: String,
    val channel: String,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val durationText: String = "",
    val publishedText: String = "",
    val publishedAtMillis: Long? = null,
    val viewCountText: String = "",
    val viewCount: Long = 0L,
    val commentCountText: String = "",
    val likeCountText: String = "",
    val matchedTrueSkateTags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
) {
    val id: String get() = videoId
    val thumbnailUrl: String get() = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    val maxResThumbnailUrl: String get() = "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg"
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$videoId"
    val isTrueSkate: Boolean get() = TrueSkateGate.isTrueSkate(this)
}

data class YouTubeComment(
    val id: String,
    val author: String,
    val text: String,
    val timeAgo: String,
    val likes: String,
)

object YouTubeComments {
    fun forClip(clip: YouTubeClip): List<YouTubeComment> = emptyList()
}

object YouTubeTrueSkateQuery {
    const val PRIMARY = "True Skate"
    val QUERIES = listOf(
        PRIMARY,
        "#trueskate",
        "True Skate shorts",
    )

    fun isTrueSkate(clip: YouTubeClip): Boolean = TrueSkateGate.isTrueSkate(clip)

    fun matchedTags(clip: YouTubeClip): List<String> = TrueSkateGate.matchedTags(clip)
}

object YouTubeBlacklist {
    val DEFAULT_TAGS: List<String> = TrueSkateBlacklistGate.PRESET_TAGS

    fun matches(clip: YouTubeClip, blacklist: List<String>): String? =
        TrueSkateBlacklistGate.matchedEntries(TrueSkateGate.metadata(clip), blacklist).firstOrNull()

    fun filter(clips: List<YouTubeClip>, blacklist: List<String>): List<YouTubeClip> =
        clips.filter { TrueSkateGate.accepts(it, blacklist) }

    fun normalize(tags: List<String>): List<String> =
        tags.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase(Locale.US) }

    fun suggestedTag(clip: YouTubeClip, blacklist: List<String>): String =
        TrueSkateGate.suggestedBlockTag(clip, blacklist)
}
