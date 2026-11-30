package com.analogy.clipdeck

import android.content.Context
import com.analogy.clipdeck.sdk.android.youtube.CompositeYouTubeSearchDataSource
import com.analogy.clipdeck.sdk.android.youtube.DemoYouTubeFeedDataSource
import com.analogy.clipdeck.sdk.android.youtube.YouTubeFeedStore
import com.analogy.clipdeck.sdk.android.youtube.YouTubeInnertubeDataSource
import com.analogy.clipdeck.sdk.android.youtube.YouTubeThumbnailCache
import com.analogy.clipdeck.sdk.android.trueskate.TrueSkateChatRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val searchDataSource = CompositeYouTubeSearchDataSource(
        primary = YouTubeInnertubeDataSource(),
        fallback = DemoYouTubeFeedDataSource(),
    )

    val feed = YouTubeFeedStore(appContext, searchDataSource)
    val thumbnails = YouTubeThumbnailCache(appContext)
    val chat = TrueSkateChatRepository()
}
