package com.analogy.clipdeck.sdk.core.youtube

enum class FeedSortOption(val label: String, val durationMillis: Long? = null) {
    ALL_TIME("All time"),
    MOST_RECENT("Most Recent"),
    DAY("Day", 86_400_000L),
    WEEK("Week", 7 * 86_400_000L),
    MONTH("Month", 30 * 86_400_000L),
    OLDEST("Oldest");

    companion object {
        val DEFAULT = MOST_RECENT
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
            FeedSortOption.ALL_TIME, FeedSortOption.MOST_RECENT ->
                withinWindow.sortedByDescending { it.publishedAtMillis ?: Long.MIN_VALUE }
            FeedSortOption.DAY, FeedSortOption.WEEK, FeedSortOption.MONTH ->
                withinWindow.sortedByDescending { it.publishedAtMillis ?: Long.MIN_VALUE }
            FeedSortOption.OLDEST -> withinWindow.sortedWith(
                compareBy<YouTubeClip> { it.publishedAtMillis == null }
                    .thenBy { it.publishedAtMillis ?: Long.MAX_VALUE },
            )
        }
    }
}
