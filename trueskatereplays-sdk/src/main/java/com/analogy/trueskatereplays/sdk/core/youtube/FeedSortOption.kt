package com.analogy.trueskatereplays.sdk.core.youtube

enum class FeedSortOption(val label: String, val durationMillis: Long? = null) {
    RELEVANT("Relevant"),
    POPULAR("Popular"),
    MOST_RECENT("Most Recent"),
    DAY("Day", 86_400_000L),
    WEEK("Week", 7 * 86_400_000L),
    MONTH("Month", 30 * 86_400_000L),
    OLDEST("Oldest");

    companion object {
        val DEFAULT = POPULAR
    }
}

object YouTubeFeedSorter {
    fun apply(
        clips: List<YouTubeClip>,
        option: FeedSortOption,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<YouTubeClip> {
        val withinWindow = option.durationMillis?.let { duration ->
            clips.filter { clip ->
                val published = clip.publishedAtMillis ?: return@filter false
                published >= nowMillis - duration
            }
        } ?: clips
        return when (option) {
            FeedSortOption.RELEVANT -> withinWindow
            FeedSortOption.POPULAR ->
                withinWindow.sortedWith(
                    compareByDescending<YouTubeClip> { it.viewCount }
                        .thenByDescending { it.publishedAtMillis ?: Long.MIN_VALUE },
                )
            FeedSortOption.MOST_RECENT, FeedSortOption.DAY, FeedSortOption.WEEK, FeedSortOption.MONTH ->
                withinWindow.sortedByDescending { it.publishedAtMillis ?: Long.MIN_VALUE }
            FeedSortOption.OLDEST -> withinWindow.sortedWith(
                compareBy<YouTubeClip> { it.publishedAtMillis == null }
                    .thenBy { it.publishedAtMillis ?: Long.MAX_VALUE },
            )
        }
    }
}
