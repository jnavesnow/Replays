package com.analogy.clipdeck.sdk.core.youtube

data class YouTubeSearchPage(
    val clips: List<YouTubeClip> = emptyList(),
    val continuation: String? = null,
)

interface YouTubeSearchDataSource {
    suspend fun search(query: String): YouTubeSearchPage

    suspend fun loadMore(query: String, continuation: String): YouTubeSearchPage =
        YouTubeSearchPage()
}
