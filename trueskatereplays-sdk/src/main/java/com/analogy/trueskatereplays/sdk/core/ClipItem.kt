package com.analogy.trueskatereplays.sdk.core

enum class FeedTab { TRENDING, RECENT, CURATED_HIGHLIGHTS }

data class ClipComment(
    val id: String,
    val clipId: String,
    val authorId: String,
    val authorName: String,
    val text: String,
    val createdAtMillis: Long,
)

data class ClipItem(
    val id: String,
    val creatorId: String,
    val creatorName: String,
    val title: String,
    val videoId: String,
    val durationSeconds: Int,
    val categoryId: String = "20",
    val tags: List<String> = emptyList(),
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val flagCount: Int = 0,
    val postedAtMillis: Long = 0L,
    val isCurated: Boolean = false,
    val hidden: Boolean = false,
) {
    val thumbnailUrl: String
        get() = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

    val watchUrl: String
        get() = "https://www.youtube.com/watch?v=$videoId"

    fun matches(tab: FeedTab): Boolean = when (tab) {
        FeedTab.TRENDING -> !hidden
        FeedTab.RECENT -> !hidden
        FeedTab.CURATED_HIGHLIGHTS -> isCurated && !hidden
    }
}
