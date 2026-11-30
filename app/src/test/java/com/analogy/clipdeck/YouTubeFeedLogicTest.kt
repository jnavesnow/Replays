package com.analogy.clipdeck

import com.analogy.clipdeck.sdk.core.trueskate.AppDestination
import com.analogy.clipdeck.sdk.core.trueskate.AppTab
import com.analogy.clipdeck.sdk.core.trueskate.destination
import com.analogy.clipdeck.sdk.core.youtube.FeedSortOption
import com.analogy.clipdeck.sdk.core.youtube.PublishedTimeParser
import com.analogy.clipdeck.sdk.core.youtube.YouTubeBlacklist
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilter
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilterEngine
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedSorter
import com.analogy.clipdeck.sdk.core.youtube.YouTubePaginator
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchPage
import com.analogy.clipdeck.sdk.core.youtube.YouTubeViewCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeFeedLogicTest {
    private val now = 2_000_000_000_000L
    private val day = 86_400_000L

    @Test
    fun blacklistMatchesTitleChannelDescriptionAndTags() {
        val clips = listOf(
            clip("title", title = "TRUE SKATE HACK line"),
            clip("channel", channel = "ModMenuChannel"),
            clip("description", description = "best clickbait trick"),
            clip("tags", tags = listOf("True Skate", "cheat")),
            clip("clean", title = "True Skate realistic line"),
        )
        val tags = listOf("hack", "mod menu", "clickbait", "cheat")
        assertEquals(listOf("clean"), YouTubeBlacklist.filter(clips, tags).map { it.videoId })
    }

    @Test
    fun defaultBlacklistDropsClickbaitAndUnrelatedVideos() {
        val clips = listOf(
            clip("new", title = "True Skate realistic line"),
            clip("spam", title = "True Skate MOD MENU giveaway"),
            clip("other", title = "Minecraft skate park"),
        )
        val filtered = YouTubeBlacklist.filter(clips, YouTubeBlacklist.DEFAULT_TAGS)
        assertEquals(listOf("new"), filtered.map { it.videoId })
    }

    @Test
    fun multiPageTokensAccumulateAndDeduplicateByVideoId() {
        val first = YouTubeSearchPage(
            clips = listOf(clip("a"), clip("b")),
            nextPageToken = "token-2",
        )
        val second = YouTubeSearchPage(
            clips = listOf(clip("b"), clip("c")),
            nextPageToken = null,
        )
        var accumulated = YouTubePaginator.merge(emptyList(), first)
        var tokens = YouTubePaginator.advance(List(3) { null }, 0, first)
        assertTrue(YouTubePaginator.hasMore(tokens))

        accumulated = YouTubePaginator.merge(accumulated, second)
        tokens = YouTubePaginator.advance(tokens, 0, second)

        assertEquals(listOf("a", "b", "c"), accumulated.map { it.videoId })
        assertFalse(YouTubePaginator.hasMore(tokens))
    }

    @Test
    fun sortLabelsAndTimeframesAreExact() {
        assertEquals(
            listOf("All time", "Most Recent", "Day", "Week", "Month", "Oldest"),
            FeedSortOption.entries.map { it.label },
        )
        assertEquals(FeedSortOption.MOST_RECENT, FeedSortOption.DEFAULT)
    }

    @Test
    fun mostRecentAndOldestSortByPublishedDate() {
        val clips = listOf(
            clip("old", published = now - 10 * day),
            clip("new", published = now - day / 2),
            clip("unknown", published = null),
        )
        assertEquals(
            listOf("new", "old", "unknown"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.ALL_TIME, now).map { it.videoId },
        )
        assertEquals(
            listOf("new", "old", "unknown"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.MOST_RECENT, now).map { it.videoId },
        )
        assertEquals(
            listOf("old", "new", "unknown"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.OLDEST, now).map { it.videoId },
        )
    }

    @Test
    fun dayWeekAndMonthFilterByTimeframe() {
        val clips = listOf(
            clip("today", published = now - 3_600_000L),
            clip("two-days", published = now - 2 * day),
            clip("old", published = now - 40 * day),
        )
        assertEquals(
            listOf("today"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.DAY, now).map { it.videoId },
        )
        assertEquals(
            listOf("today", "two-days"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.WEEK, now).map { it.videoId },
        )
        assertEquals(
            listOf("today", "two-days"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.MONTH, now).map { it.videoId },
        )
    }

    @Test
    fun viewCountParsesCompactYouTubeLabels() {
        assertEquals(1_200L, YouTubeViewCount.parse("1.2K views"))
        assertEquals(3_000_000L, YouTubeViewCount.parse("3M views"))
    }

    @Test
    fun ratingTextAlwaysUsesOneDecimal() {
        assertEquals("4.6", clip("rating").copy(rating = 4.60000004f).ratingText)
        assertEquals("4.7", clip("rating").copy(rating = 4.7f).ratingText)
    }

    @Test
    fun publishedTimeParserHandlesRelativeAndAbsoluteDates() {
        assertEquals(now - 3 * day, PublishedTimeParser.parse("3 days ago", now))
        assertEquals(now - 2 * 31_536_000_000L, PublishedTimeParser.parse("Streamed 2 years ago", now))
        assertNull(PublishedTimeParser.parse("", now))
    }

    @Test
    fun bottomNavLabelsAndChatRoutingAreExact() {
        assertEquals(
            listOf("Home", "Chat", "Star", "Notifications", "Settings"),
            AppTab.entries.map { it.label },
        )
        assertEquals(AppDestination.MESSAGES, AppTab.CHAT.destination)
        assertEquals(1, AppTab.CHAT.ordinal)
        assertEquals(AppTab.STAR.ordinal + 1, AppTab.NOTIFICATIONS.ordinal)
    }

    @Test
    fun homeCategoryEngineStillFiltersClips() {
        val clips = listOf(
            clip("park", title = "True Skate realistic park line"),
            clip("slow", title = "True Skate slow motion flip"),
            clip("plain", title = "True Skate clip"),
        )
        assertEquals(3, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.ALL).size)
        assertEquals(1, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.SPOT_OR_PARK).size)
        assertEquals(2, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.LINE_TRICK).size)
        assertEquals(1, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.REALISTIC).size)
        assertEquals(1, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.SLOW_MO).size)
        assertTrue(clips.isNotEmpty())
    }

    private fun clip(
        videoId: String,
        title: String = "True Skate $videoId",
        channel: String = "True Skate",
        description: String = "",
        tags: List<String> = emptyList(),
        published: Long? = now - 3_600_000L,
        views: Long = 1_000L,
    ) = YouTubeClip(
        videoId = videoId,
        title = title,
        channel = channel,
        description = description,
        tags = tags,
        publishedAtMillis = published,
        publishedText = if (published == null) "" else "recent",
        viewCount = views,
        viewCountText = "$views views",
    )
}
