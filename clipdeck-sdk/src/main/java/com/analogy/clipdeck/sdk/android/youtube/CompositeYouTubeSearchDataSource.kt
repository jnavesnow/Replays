package com.analogy.clipdeck.sdk.android.youtube

import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchPage

class CompositeYouTubeSearchDataSource(
    private val primary: YouTubeSearchDataSource,
    private val fallback: YouTubeSearchDataSource,
) : YouTubeSearchDataSource {
    override suspend fun search(query: String): YouTubeSearchPage = try {
        primary.search(query).takeIf { it.clips.isNotEmpty() } ?: fallback.search(query)
    } catch (error: Exception) {
        fallback.search(query)
    }

    override suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage = try {
        primary.loadMore(query, nextPageToken)
    } catch (error: Exception) {
        YouTubeSearchPage()
    }
}
