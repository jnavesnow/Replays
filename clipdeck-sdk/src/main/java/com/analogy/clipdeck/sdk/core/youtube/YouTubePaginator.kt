package com.analogy.clipdeck.sdk.core.youtube

object YouTubePaginator {
    fun merge(existing: List<YouTubeClip>, page: YouTubeSearchPage): List<YouTubeClip> =
        (existing + page.clips).distinctBy { it.videoId }

    fun advance(
        tokens: List<String?>,
        pageIndex: Int,
        page: YouTubeSearchPage,
    ): List<String?> = tokens.toMutableList().also {
        if (pageIndex in it.indices) it[pageIndex] = page.nextPageToken
    }

    fun hasMore(tokens: List<String?>): Boolean = tokens.any { !it.isNullOrBlank() }
}
