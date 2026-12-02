package com.analogy.trueskatereplays.sdk.core.youtube

data class YouTubeSearchPage(
    val clips: List<YouTubeClip> = emptyList(),
    val nextPageToken: String? = null,
    val audit: YouTubeFetchAudit = YouTubeFetchAudit(),
)

interface YouTubeSearchDataSource {
    suspend fun search(query: String): YouTubeSearchPage

    suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage =
        YouTubeSearchPage()
}
