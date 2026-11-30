package com.analogy.clipdeck

import android.content.Context
import com.analogy.clipdeck.BuildConfig
import com.analogy.clipdeck.sdk.android.trueskate.MessagesRepository
import com.analogy.clipdeck.sdk.android.youtube.CompositeYouTubeSearchDataSource
import com.analogy.clipdeck.sdk.android.youtube.DemoYouTubeFeedDataSource
import com.analogy.clipdeck.sdk.android.youtube.YouTubeDataApiDataSource
import com.analogy.clipdeck.sdk.android.youtube.YouTubeFeedStore
import com.analogy.clipdeck.sdk.android.youtube.YouTubeInnertubeDataSource
import com.analogy.clipdeck.sdk.android.youtube.YouTubeSearchHtmlDataSource
import com.analogy.clipdeck.sdk.android.youtube.YouTubeThumbnailCache
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchDataSource

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val innertubeDataSource = YouTubeInnertubeDataSource(BuildConfig.YOUTUBE_INNERTUBE_KEY)

    private val htmlDataSource = YouTubeSearchHtmlDataSource(
        parser = innertubeDataSource,
        apiKey = BuildConfig.YOUTUBE_INNERTUBE_KEY,
    )

    private val primaryDataSource: YouTubeSearchDataSource =
        if (BuildConfig.YOUTUBE_API_KEY.isNotBlank()) {
            YouTubeDataApiDataSource(BuildConfig.YOUTUBE_API_KEY)
        } else {
            htmlDataSource
        }

    private val secondaryDataSource = CompositeYouTubeSearchDataSource(
        primary = innertubeDataSource,
        fallback = DemoYouTubeFeedDataSource(),
    )

    private val searchDataSource = CompositeYouTubeSearchDataSource(
        primary = primaryDataSource,
        fallback = secondaryDataSource,
    )

    val feed = YouTubeFeedStore(appContext, searchDataSource)
    val thumbnails = YouTubeThumbnailCache(appContext)
    val messages = MessagesRepository()
}
