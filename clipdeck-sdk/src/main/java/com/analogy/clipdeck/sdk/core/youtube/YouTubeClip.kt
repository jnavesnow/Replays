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
        "The physics in this are unreal compared to the old versions.",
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

enum class YouTubeFeedFilter(val label: String) {
    ALL("All"),
    SPOT_OR_PARK("Spot / Park"),
    LINE_TRICK("Line / Trick"),
    REALISTIC("Realistic"),
    SLOW_MO("Slow-Mo"),
}

object YouTubeTrueSkateQuery {
    const val PRIMARY = "True Skate"
    val QUERIES = listOf(
        PRIMARY,
        "True Skate clips",
        "True Skate realistic",
        "True Skate edit",
        "True Skate line",
        "True Skate montage",
    )
    val TERMS = listOf(
        "true skate", "trueskate", "true-skate", "skateboard", "skate",
        "ramp", "park", "line", "trick", "grind", "flip", "realistic",
    )

    fun isTrueSkate(clip: YouTubeClip): Boolean =
        TERMS.any { term -> contains(clip.title, term) || contains(clip.description, term) || clip.tags.any { contains(it, term) } }

    fun matchedTags(clip: YouTubeClip): List<String> {
        val haystack = listOf(clip.title, clip.description, clip.channel).joinToString(" ")
        return TERMS.filter { contains(haystack, it) }.map { term ->
            when (term) {
                "true skate", "trueskate", "true-skate" -> "True Skate"
                "skateboard", "skate" -> "Skate"
                else -> term.replaceFirstChar { it.uppercase() }
            }
        }.distinct()
    }

    private fun contains(haystack: String, needle: String): Boolean =
        haystack.contains(needle, ignoreCase = true)
}

object YouTubeFeedFilterEngine {
    fun apply(clips: List<YouTubeClip>, filter: YouTubeFeedFilter): List<YouTubeClip> = when (filter) {
        YouTubeFeedFilter.ALL -> clips
        YouTubeFeedFilter.SPOT_OR_PARK -> clips.filter { matches(it, listOf("spot", "park", "ramp", "stairs")) }
        YouTubeFeedFilter.LINE_TRICK -> clips.filter { matches(it, listOf("line", "trick", "grind", "flip", "combo")) }
        YouTubeFeedFilter.REALISTIC -> clips.filter { matches(it, listOf("realistic", "real physics", "simulation")) }
        YouTubeFeedFilter.SLOW_MO -> clips.filter { matches(it, listOf("slow", "slowmo", "slow-mo", "0.25x", "0.5x")) }
    }

    private fun matches(clip: YouTubeClip, terms: List<String>): Boolean {
        val haystack = listOf(clip.title, clip.description, clip.channel).plus(clip.tags).joinToString(" ")
        return terms.any { haystack.contains(it, ignoreCase = true) }
    }
}

object YouTubeBlacklist {
    val DEFAULT_TAGS = listOf(
        "hack", "cheat", "mod menu", "modded", "glitch", "clickbait",
        "prank", "giveaway", "fake", "fortnite", "minecraft", "gta",
        "subway surfers", "unrelated", "hate",
    )

    fun matches(clip: YouTubeClip, blacklist: List<String>): String? {
        val fields = listOf(clip.title, clip.channel, clip.description) + clip.tags
        return blacklist.firstOrNull { entry ->
            val needle = entry.trim()
            needle.isNotBlank() && fields.any { field -> matchesField(field, needle) }
        }
    }

    fun filter(clips: List<YouTubeClip>, blacklist: List<String>): List<YouTubeClip> =
        clips.filter { matches(it, blacklist) == null }

    fun normalize(tags: List<String>): List<String> =
        tags.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }

    fun suggestedTag(clip: YouTubeClip, blacklist: List<String>): String {
        val candidates = clip.matchedTrueSkateTags + clip.tags + listOf(clip.channel)
        return candidates.firstOrNull { candidate ->
            candidate.isNotBlank() && blacklist.none { entry -> matchesField(candidate, entry.trim()) }
        } ?: clip.channel.ifBlank { clip.title }
    }

    private val tokenPattern = Regex(
        "[A-Z]+(?=[A-Z][a-z])|[A-Z]?[a-z]+|[0-9]+|[A-Z]+",
    )

    private fun tokens(value: String): List<String> =
        tokenPattern.findAll(value).map { it.value.lowercase(Locale.US) }.toList()

    private fun matchesField(field: String, needle: String): Boolean {
        val haystack = tokens(field)
        val wanted = tokens(needle)
        if (wanted.isEmpty()) return false
        return haystack.indices.any { start ->
            start + wanted.size <= haystack.size &&
                (0 until wanted.size).all { offset -> haystack[start + offset] == wanted[offset] }
        }
    }
}
