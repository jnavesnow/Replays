package com.analogy.clipdeck.sdk.core.youtube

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
    val rating: Float = 4.7f,
    val matchedTrueSkateTags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
) {
    val id: String get() = videoId
    val thumbnailUrl: String get() = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    val maxResThumbnailUrl: String get() = "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg"
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$videoId"
    val ratingText: String get() = String.format(Locale.US, "%.1f", rating)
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
    private val authors = listOf(
        "DeckRider22",
        "Kingpin Kev",
        "TrueSkateMia",
        "BoardLab",
        "LineHunter",
        "CrewChief",
        "GrindSet",
        "MobileSkater",
    )
    private val messages = listOf(
        "That line is so clean. The pop on the last trick was perfect.",
        "The physics in this game are unreal compared to the old versions.",
        "Been trying this spot for days, thanks for the angle!",
        "Best True Skate upload this week, no contest.",
        "That grind timing is ridiculously satisfying.",
        "Can you do a slow motion replay of the final flip?",
    )
    private val times = listOf("2h", "5h", "1d", "3d", "1w", "2w")

    fun forClip(clip: YouTubeClip): List<YouTubeComment> {
        val seed = Math.floorMod(clip.videoId.hashCode(), authors.size)
        return messages.mapIndexed { index, message ->
            YouTubeComment(
                id = "${clip.videoId}-$index",
                author = authors[Math.floorMod(seed + index, authors.size)],
                text = message,
                timeAgo = times[Math.floorMod(seed + index * 3, times.size)],
                likes = "${Math.floorMod(seed * 31 + index * 17, 900) + 3}",
            )
        }
    }
}

object YouTubeTrueSkateQuery {
    const val PRIMARY = "True Skate"
    val QUERIES = listOf(
        PRIMARY,
        "#trueskate",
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
